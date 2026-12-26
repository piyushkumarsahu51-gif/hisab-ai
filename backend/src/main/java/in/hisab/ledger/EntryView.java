package in.hisab.ledger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record EntryView(UUID id, String entryType, String paymentMode, UUID partyId,
                        BigDecimal amount, LocalDate entryDate, String description) {
}
