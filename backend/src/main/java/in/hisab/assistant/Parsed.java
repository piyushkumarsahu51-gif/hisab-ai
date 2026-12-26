package in.hisab.assistant;

import java.math.BigDecimal;

/** What the model understood. Untrusted until checked and confirmed. */
record Parsed(String intent, String entryType, String party,
              BigDecimal amount, String paymentMode,
              String queryType, String period) {
}
