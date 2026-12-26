package in.hisab.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import in.hisab.IntegrationTest;
import in.hisab.ledger.LedgerService;
import in.hisab.ledger.NewEntry;
import in.hisab.party.PartyService;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class QuestionAnswererTest extends IntegrationTest {
    @Autowired QuestionAnswerer answerer;
    @Autowired PartyService parties;
    @Autowired LedgerService ledger;

    @Test
    void answersFromSavedEntries() {
        String name = "Buyer " + UUID.randomUUID();
        UUID id = parties.create(name, null).id();
        ledger.create(UUID.randomUUID(), new NewEntry("SALE", "CREDIT", id,
                new BigDecimal("175000"), null, null));

        assertThat(answerer.answer(question("BALANCE", null, name)))
                .contains("₹1,75,000.00", "lene hain");
        assertThat(answerer.answer(question("TOTAL", "SALE", name)))
                .contains("₹1,75,000.00");
        assertThat(answerer.answer(question("LAST", "SALE", name)))
                .contains("₹1,75,000.00");
        assertThat(answerer.answer(question("DETAILS", null, name)))
                .contains("₹1,75,000.00", "(udhaar)", "lene hain");
        assertThat(answerer.answer(question("TOTAL", null, name)))
                .contains("ki entries");
        assertThat(answerer.answer(question("BALANCE", null, "r " + name)))
                .contains("lene hain");
        assertThat(answerer.answer(question("BALANCE", null, "Nobody " + UUID.randomUUID())))
                .contains("nahi mili");
    }

    private Parsed question(String queryType, String entryType, String party) {
        return new Parsed("QUESTION", entryType, party, null, null, queryType, null);
    }
}
