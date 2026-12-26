package in.hisab.assistant;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

@Component
class OllamaParser implements AiParser {
    private static final String SCHEMA = """
            {"type":"object",
             "properties":{
              "intent":{"type":"string","enum":["ENTRY","QUESTION","OTHER"]},
              "entryType":{"type":["string","null"],
                "enum":["PURCHASE","SALE","PAYMENT_IN","PAYMENT_OUT","EXPENSE",null]},
              "party":{"type":["string","null"]},
              "amount":{"type":["number","null"]},
              "paymentMode":{"type":["string","null"],
                "enum":["CASH","UPI","BANK","CREDIT",null]},
              "queryType":{"type":["string","null"],"enum":["BALANCE","TOTAL","LAST","DETAILS",null]},
              "period":{"type":["string","null"],"enum":["TODAY","YESTERDAY","THIS_WEEK",
                "LAST_WEEK","THIS_MONTH","LAST_MONTH","OTHER",null]}},
             "required":["intent","entryType","party","amount","paymentMode",
               "queryType","period"]}
            """;

    record Message(String content) {
    }

    record Reply(Message message) {
    }

    private final RestClient client;
    private final JsonMapper json;
    private final String model;
    private final String prompt;

    OllamaParser(JsonMapper json,
                 @Value("${hisab.ai.base-url:http://localhost:11434}") String baseUrl,
                 @Value("${hisab.ai.model:gemma4:12b}") String model) throws IOException {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build());
        factory.setReadTimeout(Duration.ofSeconds(90));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.json = json;
        this.model = model;
        this.prompt = new ClassPathResource("ai-system-prompt.txt")
                .getContentAsString(StandardCharsets.UTF_8);
    }

    @Override
    public Parsed parse(String sentence) {
        Map<String, Object> body = Map.of(
                "model", model, "stream", false, "think", false, "keep_alive", "30m",
                "format", json.readTree(SCHEMA),
                "options", Map.of("temperature", 0),
                "messages", List.of(
                        Map.of("role", "system", "content", prompt),
                        Map.of("role", "user", "content", sentence)));
        Reply reply = client.post().uri("/api/chat").body(body).retrieve().body(Reply.class);
        return json.readValue(reply.message().content(), Parsed.class);
    }
}
