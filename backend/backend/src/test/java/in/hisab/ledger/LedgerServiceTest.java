package in.hisab.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import in.hisab.IntegrationTest;
import in.hisab.party.PartyService;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;

class LedgerServiceTest extends IntegrationTest {
    @Autowired LedgerService ledger;
    @Autowired PartyService parties;

    UUID sahu;

    @BeforeEach
    void createParty() {
        sahu = parties.create("Test Supplier " + UUID.randomUUID(), null).id();
    }

    @Test
    void creditPurchaseAndPaymentGiveTheBalance() {
        add("PURCHASE", "CREDIT", "10000");
        add("PAYMENT_OUT", "CASH", "4000");
        assertBalance("-6000");
    }

    @Test
    void cashPurchaseDoesNotChangeTheBalance() {
        add("PURCHASE", "CASH", "500");
        assertBalance("0");
    }

    @Test
    void retryIsSavedOnce() {
        UUID key = UUID.randomUUID();
        NewEntry purchase = entry("PURCHASE", "CREDIT", "10000");
        assertThat(ledger.create(key, purchase).id())
                .isEqualTo(ledger.create(key, purchase).id());
        assertBalance("-10000");
    }

    @Test
    void correctionReplacesTheOldEntry() {
        EntryView old = add("PURCHASE", "CREDIT", "10000");
        add("PAYMENT_OUT", "CASH", "4000");
        UUID key = UUID.randomUUID();

        EntryView fixed = ledger.correct(old.id(), key, entry("PURCHASE", "CREDIT", "12000"));
        EntryView retry = ledger.correct(old.id(), key, entry("PURCHASE", "CREDIT", "12000"));

        assertThat(retry.id()).isEqualTo(fixed.id());
        assertBalance("-8000");
        assertThatThrownBy(() -> ledger.correct(old.id(), UUID.randomUUID(),
                entry("PURCHASE", "CREDIT", "13000")))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void cancelledEntryIsNotCounted() {
        add("PURCHASE", "CREDIT", "10000");
        EntryView mistake = add("PURCHASE", "CREDIT", "700");
        ledger.cancel(mistake.id());
        ledger.cancel(mistake.id());
        assertBalance("-10000");
    }

    @Test
    void udhaarNeedsAParty() {
        NewEntry noParty = new NewEntry("SALE", "CREDIT", null,
                new BigDecimal("100"), null, null);
        assertThatThrownBy(() -> ledger.create(UUID.randomUUID(), noParty))
                .isInstanceOf(ResponseStatusException.class);
    }

    private NewEntry entry(String type, String mode, String amount) {
        return new NewEntry(type, mode, sahu, new BigDecimal(amount), null, null);
    }

    private EntryView add(String type, String mode, String amount) {
        return ledger.create(UUID.randomUUID(), entry(type, mode, amount));
    }

    private void assertBalance(String expected) {
        BigDecimal actual = ledger.balances().stream()
                .filter(b -> b.partyId().equals(sahu))
                .findFirst().orElseThrow().balance();
        assertThat(actual).isEqualByComparingTo(expected);
    }
}
