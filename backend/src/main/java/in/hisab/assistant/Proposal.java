package in.hisab.assistant;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** A suggestion for the user to check. Nothing has been saved. */
public record Proposal(String intent, String entryType, UUID partyId, String newPartyName,
                       BigDecimal amount, String paymentMode, LocalDate entryDate,
                       List<String> warnings, String answer) {
}
