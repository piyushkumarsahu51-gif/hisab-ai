package in.hisab.assistant;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Reads amounts such as "paune do lakh" without using AI. */
final class NumberWords {
    private static final Map<String, String> UNITS = Map.ofEntries(
            Map.entry("ek", "1"), Map.entry("do", "2"), Map.entry("teen", "3"),
            Map.entry("char", "4"), Map.entry("chaar", "4"), Map.entry("paanch", "5"),
            Map.entry("panch", "5"), Map.entry("che", "6"), Map.entry("chhe", "6"),
            Map.entry("saat", "7"), Map.entry("aath", "8"), Map.entry("nau", "9"),
            Map.entry("das", "10"), Map.entry("pandrah", "15"), Map.entry("bees", "20"),
            Map.entry("pachees", "25"), Map.entry("tees", "30"), Map.entry("chalis", "40"),
            Map.entry("pachas", "50"), Map.entry("pachaas", "50"));
    private static final Map<String, String> SCALES = Map.of(
            "sau", "100", "hazaar", "1000", "hazar", "1000", "hajar", "1000",
            "thousand", "1000", "lakh", "100000", "lac", "100000", "crore", "10000000");
    private static final Map<String, String> SHIFTS = Map.of(
            "sawa", "0.25", "paune", "-0.25", "sade", "0.5", "saade", "0.5", "sadhe", "0.5");

    private NumberWords() {
    }

    /** Empty unless the sentence has exactly one amount. */
    static Optional<BigDecimal> amount(String sentence) {
        String[] w = sentence.toLowerCase()
                .replaceAll("(?<=\\d),(?=\\d)", "")
                .split("[^a-z0-9.]+");
        List<BigDecimal> found = new ArrayList<>();
        for (int i = 0; i < w.length; i++) {
            String word = w[i].replaceAll("\\.+$", "");
            boolean digits = word.matches("\\d+(\\.\\d+)?");
            BigDecimal value = null;
            int next = i + 1;

            if (SHIFTS.containsKey(word)) {
                String base = next < w.length ? number(w[next]) : null;
                value = new BigDecimal(base == null ? "1" : base)
                        .add(new BigDecimal(SHIFTS.get(word)));
                if (base != null) {
                    next++;
                }
            } else if (word.equals("dedh")) {
                value = new BigDecimal("1.5");
            } else if (word.equals("dhai")) {
                value = new BigDecimal("2.5");
            } else if (number(word) != null) {
                value = new BigDecimal(number(word));
            }
            if (value == null) {
                continue;
            }
            if (next < w.length && SCALES.containsKey(w[next])) {
                found.add(value.multiply(new BigDecimal(SCALES.get(w[next]))));
                i = next;
            } else if (digits) {
                // Words like "do" need hazaar etc. after them; "kar do" is not 2
                found.add(value);
            }
        }
        return found.size() == 1 ? Optional.of(found.get(0)) : Optional.empty();
    }

    private static String number(String word) {
        return word.matches("\\d+(\\.\\d+)?") ? word : UNITS.get(word);
    }
}
