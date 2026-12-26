package in.hisab.ledger;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record NewEntry(
        @NotBlank String entryType,
        @Pattern(regexp = "CASH|UPI|BANK|CREDIT") String paymentMode,
        UUID partyId,
        @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount,
        LocalDate entryDate,
        @Size(max = 500) String description) {
}
