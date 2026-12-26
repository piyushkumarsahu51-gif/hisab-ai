package in.hisab.ledger;

import java.math.BigDecimal;
import java.util.UUID;

/** Positive: the party owes the shop. Negative: the shop owes the party. */
public record BalanceView(UUID partyId, String name, BigDecimal balance) {
}
