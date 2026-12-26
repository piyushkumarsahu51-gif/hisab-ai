package in.hisab.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class RuleParserTest {
    private static final List<String> PARTIES = List.of("Sahu Traders", "Ramesh", "Vinay");

    @Test
    void understandsClearEntries() {
        entry("Sahu Traders se 10000 ka maal udhaar aaya", "PURCHASE", "10000", "CREDIT");
        entry("Ramesh ko dhai hazaar diye", "PAYMENT_OUT", "2500", null);
        entry("Ramesh ne 500 wapas diye", "PAYMENT_IN", "500", null);
        entry("Aaj 15000 ki sale hui", "SALE", "15000", null);
        entry("Ramesh ko paune do lakh ka maal udhaar diya", "SALE", "175000", "CREDIT");
    }

    @Test
    void understandsClearQuestions() {
        question("r sahu traders ka koi paisa bacha hai kya dene ya lene ko", "BALANCE", null);
        question("Is mahine kitni sale hui?", "TOTAL", "THIS_MONTH");
        question("sab details dedo", "DETAILS", null);
    }

    @Test
    void leavesUnsureSentencesToTheModel() {
        for (String text : List.of(
                "Vinay ko 1000 bricks diye hai ek bricks 3.5 rs ka hota hai",
                "Vinay ko 1000 bricks diye",
                "Mohan ko 500 diye",
                "Ramesh ko 500 nahi diye",
                "Ramesh ko do hazaar paanch sau diye",
                "November mein kitni sale hui",
                "Sahu Traders se last maal kab liya tha")) {
            assertThat(RuleParser.parse(text, PARTIES)).as(text).isEmpty();
        }
    }

    @Test
    void multipliesQuantityByRate() {
        calculated("biscuits k 2000 packets aae hai ek packet 5 rs ka hai", "PURCHASE", "10000");
        calculated("Vinay ko 1000 bricks diye hai ek bricks 3.5 rs ka hota hai", "SALE", "3500");
        calculated("Sahu Traders se 50 kg chawal aaya ek kg 40 rs ka", "PURCHASE", "2000");
    }

    @Test
    void doesNotMultiplyWhenUnsure() {
        for (String text : List.of(
                "2000 packets nahi aaye ek packet 5 rs ka hai",
                "10 dozen kele aaye ek piece 5 rs ka hai",
                "Mohan ko 1000 bricks diye ek brick 3 rs ka",
                "2000 packets aaye ek packet 5 rs ka hai 100 wapas kiye",
                "3 packet aaye ek packet 0.333 rs ka")) {
            assertThat(RuleParser.calculated(text, PARTIES)).as(text).isEmpty();
        }
    }

    private void calculated(String text, String type, String amount) {
        Parsed p = RuleParser.calculated(text, PARTIES).orElseThrow().parsed();
        assertThat(p.entryType()).isEqualTo(type);
        assertThat(p.amount()).isEqualByComparingTo(amount);
    }

    private void entry(String text, String type, String amount, String mode) {
        Parsed p = RuleParser.parse(text, PARTIES).orElseThrow();
        assertThat(p.entryType()).isEqualTo(type);
        assertThat(p.amount()).isEqualByComparingTo(amount);
        assertThat(p.paymentMode()).isEqualTo(mode);
    }

    private void question(String text, String queryType, String period) {
        Parsed p = RuleParser.parse(text, PARTIES).orElseThrow();
        assertThat(p.queryType()).isEqualTo(queryType);
        assertThat(p.period()).isEqualTo(period);
    }
}
