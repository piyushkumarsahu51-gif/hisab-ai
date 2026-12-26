package in.hisab.assistant;

import in.hisab.ledger.BalanceView;
import in.hisab.ledger.EntryView;
import in.hisab.ledger.LedgerService;
import in.hisab.party.PartyService;
import in.hisab.party.PartyView;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Writes answers from database figures. The AI never supplies a number here. */
@Component
class QuestionAnswerer {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
    private static final Map<String, String> WORDS = Map.of(
            "PURCHASE", "purchase", "SALE", "sale", "EXPENSE", "kharcha",
            "PAYMENT_IN", "paise mile", "PAYMENT_OUT", "paise diye");

    private record Range(LocalDate from, LocalDate to) {
    }

    private final PartyService parties;
    private final LedgerService ledger;

    QuestionAnswerer(PartyService parties, LedgerService ledger) {
        this.parties = parties;
        this.ledger = ledger;
    }

    String answer(Parsed q) {
        PartyView party = null;
        if (q.party() != null && !q.party().isBlank()) {
            String name = cleanName(q.party()).toLowerCase();
            List<PartyView> all = parties.list();
            var matches = all.stream().filter(p -> p.name().toLowerCase().equals(name)).toList();
            if (matches.isEmpty()) {
                matches = all.stream().filter(p -> p.name().toLowerCase().contains(name)).toList();
            }
            if (matches.isEmpty()) {
                return "\"" + q.party() + "\" naam ki koi party nahi mili.";
            }
            if (matches.size() > 1) {
                return "Kaunsi party? " + String.join(", ",
                        matches.stream().map(PartyView::name).toList());
            }
            party = matches.get(0);
        }
        // "diye hai ya liye hai" has no single type, so show everything for that party
        if (party != null && "TOTAL".equals(q.queryType()) && q.entryType() == null) {
            return details(party);
        }
        return switch (String.valueOf(q.queryType())) {
            case "DETAILS" -> details(party);
            case "BALANCE" -> balance(party);
            case "TOTAL" -> total(q, party);
            case "LAST" -> last(q, party);
            default -> "Yeh sawaal main abhi samajh nahi paata.";
        };
    }

    private String details(PartyView party) {
        List<EntryView> entries = ledger.history(party == null ? null : party.id());
        if (entries.isEmpty()) {
            return (party == null ? "" : party.name() + ": ") + "koi entry nahi mili.";
        }
        StringBuilder out = new StringBuilder(party == null
                ? "Sabhi entries:" : party.name() + " ki entries:");
        out.append(totals(party == null ? null : party.id()));
        for (EntryView e : entries) {
            out.append("\n• ").append(e.entryDate().format(DATE))
                    .append(": ").append(WORDS.getOrDefault(e.entryType(), e.entryType()))
                    .append(" ").append(rupees(e.amount()));
            if ("CREDIT".equals(e.paymentMode())) {
                out.append(" (udhaar)");
            }
            if (e.description() != null) {
                out.append(" \"").append(e.description()).append("\"");
            }
        }
        if (entries.size() == 20) {
            out.append("\n(Sirf aakhri 20 dikhayi hain.)");
        }
        out.append("\n").append(balance(party));
        return out.append("\nQuantity abhi alag se save nahi hoti, upar ke note dekhiye.").toString();
    }

    /** Drops a leading "r", "aur" or "or" that was read as part of the name. */
    static String cleanName(String name) {
        return name.strip().replaceFirst("(?i)^(aur|or|r)\\s+", "");
    }

    /** All-time totals, so they stay right even when the list is cut off. */
    private String totals(UUID partyId) {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        StringBuilder out = new StringBuilder();
        for (String type : List.of("SALE", "PURCHASE", "EXPENSE", "PAYMENT_IN", "PAYMENT_OUT")) {
            BigDecimal sum = ledger.total(type, partyId, LocalDate.of(2000, 1, 1), today);
            // Sale, purchase and kharcha always show; payments only if there are any
            if (sum.signum() != 0 || !type.startsWith("PAYMENT")) {
                out.append("\nTotal ").append(WORDS.get(type)).append(": ").append(rupees(sum));
            }
        }
        return out.append("\n").toString();
    }

    private String balance(PartyView party) {
        List<BalanceView> all = ledger.balances();
        if (party == null) {
            BigDecimal get = BigDecimal.ZERO;
            BigDecimal give = BigDecimal.ZERO;
            for (BalanceView b : all) {
                if (b.balance().signum() > 0) {
                    get = get.add(b.balance());
                } else {
                    give = give.add(b.balance().negate());
                }
            }
            return "Sabhi parties: lene hain " + rupees(get) + ", dene hain " + rupees(give) + ".";
        }
        UUID id = party.id();
        BigDecimal value = all.stream().filter(b -> b.partyId().equals(id))
                .map(BalanceView::balance).findFirst().orElse(BigDecimal.ZERO);
        if (value.signum() == 0) {
            return party.name() + " ka koi baaki nahi hai.";
        }
        return value.signum() > 0
                ? party.name() + " se aapko " + rupees(value) + " lene hain."
                : "Aapko " + party.name() + " ko " + rupees(value.negate()) + " dene hain.";
    }

    private String total(Parsed q, PartyView party) {
        if (q.entryType() == null) {
            return "Kiska total chahiye: sale, purchase ya kharcha?";
        }
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate first = today.withDayOfMonth(1);
        Range range = switch (String.valueOf(q.period())) {
            case "TODAY" -> new Range(today, today);
            case "YESTERDAY" -> new Range(today.minusDays(1), today.minusDays(1));
            case "THIS_WEEK" -> new Range(monday, today);
            case "LAST_WEEK" -> new Range(monday.minusWeeks(1), monday.minusDays(1));
            case "THIS_MONTH" -> new Range(first, today);
            case "LAST_MONTH" -> new Range(first.minusMonths(1), first.minusDays(1));
            case "null" -> new Range(LocalDate.of(2000, 1, 1), today);
            default -> null;
        };
        if (range == null) {
            return "Is date range ka total main abhi nahi nikal sakta.";
        }
        BigDecimal sum = ledger.total(q.entryType(), party == null ? null : party.id(),
                range.from(), range.to());
        String when = q.period() == null ? "Ab tak"
                : range.from().format(DATE) + " se " + range.to().format(DATE) + " tak";
        return when + (party == null ? "" : ", " + party.name()) + ": total "
                + WORDS.getOrDefault(q.entryType(), q.entryType()) + " " + rupees(sum) + ".";
    }

    private String last(Parsed q, PartyView party) {
        return ledger.last(q.entryType(), party == null ? null : party.id())
                .map(e -> "Aakhri " + WORDS.getOrDefault(e.entryType(), e.entryType())
                        + (party == null ? "" : " (" + party.name() + ")") + ": "
                        + e.entryDate().format(DATE) + " ko " + rupees(e.amount()) + ".")
                .orElse("Koi entry nahi mili.");
    }

    /** Indian grouping, for example ₹1,75,000.00 */
    static String rupees(BigDecimal value) {
        String[] parts = value.setScale(2).toPlainString().split("\\.");
        String whole = parts[0];
        if (whole.length() > 3) {
            String head = whole.substring(0, whole.length() - 3);
            whole = head.replaceAll("(?<=\\d)(?=(\\d\\d)+$)", ",")
                    + "," + whole.substring(whole.length() - 3);
        }
        return "₹" + whole + "." + parts[1];
    }
}
