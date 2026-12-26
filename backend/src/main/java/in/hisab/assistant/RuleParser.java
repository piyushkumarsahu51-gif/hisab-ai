package in.hisab.assistant;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Understands clear, common sentences without the AI model.
 * It must answer only when sure: any unexpected word means "ask the model".
 */
final class RuleParser {
    private static final String PARTY = "\u0001";
    private static final Set<String> NUMBER_WORDS = Set.of(("ek do teen char chaar paanch panch che chhe saat"
            + " aath nau das pandrah bees pachees tees chalis pachas pachaas sawa paune sade saade sadhe dedh"
            + " dhai sau hazaar hazar hajar thousand lakh lac crore").split(" "));

    private static final String DAY = "(?:(?:aaj|kal|parso) )?";
    private static final String RS = "(?: (?:rs|rupaye|rupees|rupay))?";
    private static final String A = "(?<a>.+?)" + RS;
    private static final String MODE = "(?: (?<m>cash|upi|bank|udhaar|udhar))?(?: (?:se|me|mein))?";

    private record Rule(String type, Pattern pattern) {
        Rule(String type, String regex) {
            this(type, Pattern.compile(DAY + regex + "(?: (?:hai|h|tha))?"));
        }
    }

    private static final List<Rule> RULES = List.of(
            new Rule("PURCHASE", PARTY + " se " + A + " ka maal" + MODE + " (?:aaya|aya|kharida|liya)"),
            new Rule("SALE", PARTY + " ko " + A + " ka maal" + MODE + " (?:diya|becha|bheja)"),
            new Rule("PAYMENT_OUT", PARTY + " ko " + A + MODE + " (?:diye|diya)"),
            new Rule("PAYMENT_IN", PARTY + " se " + A + MODE + " (?:mile|mila|liye)"),
            new Rule("PAYMENT_IN", PARTY + " ne " + A + "(?: wapas)?" + MODE + " (?:diye|diya|lautaye)"),
            new Rule("SALE", A + " ki" + MODE + " (?:sale|bikri) hui"),
            new Rule("EXPENSE", A + "(?: ka)?" + MODE + " kharcha hua"));

    private static final Set<String> BALANCE = Set.of("baaki", "baki", "bacha", "pending", "balance");
    private static final Set<String> BALANCE_OTHER = words("r aur ka ki ko se ne koi kitna kitne kitni"
            + " paisa paise hai h kya dene lene dena lena ya rupaye rs mujhe " + PARTY);
    private static final Set<String> DETAIL = Set.of("detail", "details", "hisab", "hisaab", "statement");
    private static final Set<String> DETAIL_OTHER = words("r aur sab sabhi sara saara sari saari pura poora"
            + " ka ki ke ko se de do dedo dikhao batao hai h koi kya uska uski uske unka unki iska iski"
            + " mujhe entry entries " + PARTY);
    private static final Set<String> TOTAL_OTHER = words("r aur ka ki ke ko se total hai h hui hua " + PARTY);

    private RuleParser() {
    }

    static Optional<Parsed> parse(String sentence, List<String> partyNames) {
        String text = " " + sentence.toLowerCase()
                .replaceAll("(?<=\\d),(?=\\d)", "")
                .replaceAll("[?!,]|\\.(?!\\d)|₹", " ")
                .replaceAll("\\s+", " ").strip() + " ";

        // Longest name first, so "Sahu Traders" wins over "Sahu"
        String party = partyNames.stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .filter(n -> text.contains(" " + n.toLowerCase() + " "))
                .findFirst().orElse(null);
        String s = (party == null ? text
                : text.replace(" " + party.toLowerCase() + " ", " " + PARTY + " ")).strip();

        Optional<Parsed> entry = entry(s, party);
        return entry.isPresent() ? entry : question(s, party);
    }

    private static Optional<Parsed> entry(String s, String party) {
        for (Rule rule : RULES) {
            Matcher m = rule.pattern().matcher(s);
            if (!m.matches() || !isAmount(m.group("a"))) {
                continue;
            }
            Optional<BigDecimal> amount = NumberWords.amount(m.group("a"));
            if (amount.isEmpty()) {
                continue;
            }
            String mode = m.group("m");
            if (mode != null) {
                mode = mode.startsWith("udh") ? "CREDIT" : mode.toUpperCase();
            }
            boolean payment = rule.type().startsWith("PAYMENT");
            if (payment && "CREDIT".equals(mode)) {
                return Optional.empty();
            }
            return Optional.of(new Parsed("ENTRY", rule.type(), party, amount.get(), mode, null, null));
        }
        return Optional.empty();
    }

    private static boolean isAmount(String phrase) {
        return Arrays.stream(phrase.split(" "))
                .allMatch(w -> w.matches("\\d+(\\.\\d+)?") || NUMBER_WORDS.contains(w));
    }

    private static Optional<Parsed> question(String s, String party) {
        List<String> words = Arrays.asList(s.split(" "));
        if (has(words, BALANCE) && only(words, BALANCE, BALANCE_OTHER)) {
            return ask("BALANCE", null, party, null);
        }
        if (has(words, DETAIL) && only(words, DETAIL, DETAIL_OTHER)) {
            return ask("DETAILS", null, party, null);
        }
        return total(s, party);
    }

    private static Optional<Parsed> total(String s, String party) {
        String rest = " " + s + " ";
        String period = null;
        String[][] periods = {{"pichhle hafte", "LAST_WEEK"}, {"pichle hafte", "LAST_WEEK"},
            {"pichhle mahine", "LAST_MONTH"}, {"pichle mahine", "LAST_MONTH"},
            {"is hafte", "THIS_WEEK"}, {"is mahine", "THIS_MONTH"}, {"aaj", "TODAY"}, {"kal", "YESTERDAY"}};
        for (String[] p : periods) {
            if (rest.contains(" " + p[0] + " ")) {
                period = p[1];
                rest = rest.replace(" " + p[0] + " ", " ");
                break;
            }
        }
        List<String> words = Arrays.asList(rest.strip().split(" "));
        if (!has(words, Set.of("kitna", "kitni", "kitne"))) {
            return Optional.empty();
        }
        String type = null;
        int types = 0;
        for (String w : words) {
            String found = switch (w) {
                case "sale", "bikri" -> "SALE";
                case "purchase", "kharidi" -> "PURCHASE";
                case "kharcha" -> "EXPENSE";
                default -> null;
            };
            if (found != null) {
                type = found;
                types++;
            }
        }
        Set<String> keys = Set.of("kitna", "kitni", "kitne", "sale", "bikri", "purchase", "kharidi", "kharcha");
        return types == 1 && only(words, keys, TOTAL_OTHER)
                ? ask("TOTAL", type, party, period) : Optional.empty();
    }

    private static Optional<Parsed> ask(String queryType, String entryType, String party, String period) {
        return Optional.of(new Parsed("QUESTION", entryType, party, null, null, queryType, period));
    }

    private static boolean has(List<String> words, Set<String> keys) {
        return words.stream().anyMatch(keys::contains);
    }

    private static boolean only(List<String> words, Set<String> keys, Set<String> others) {
        return words.stream().allMatch(w -> keys.contains(w) || others.contains(w));
    }

    private static Set<String> words(String list) {
        return Set.of(list.split(" "));
    }
}
