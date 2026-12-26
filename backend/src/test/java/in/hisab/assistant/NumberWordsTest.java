package in.hisab.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NumberWordsTest {
    @Test
    void readsShopNumbers() {
        check("paune do lakh ka maal", "175000");
        check("paune teen hazaar ka maal", "2750");
        check("sawa lakh", "125000");
        check("dhai hazaar diye", "2500");
        check("sade teen hazaar", "3500");
        check("10,000 ka maal", "10000");
    }

    @Test
    void givesUpWhenUnsure() {
        assertThat(NumberWords.amount("do hazaar paanch sau")).isEmpty();
        assertThat(NumberWords.amount("entry kar do")).isEmpty();
    }

    private void check(String text, String expected) {
        assertThat(NumberWords.amount(text).orElseThrow()).isEqualByComparingTo(expected);
    }
}
