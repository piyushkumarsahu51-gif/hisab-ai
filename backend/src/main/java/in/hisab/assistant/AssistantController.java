package in.hisab.assistant;

import in.hisab.business.CurrentBusiness;
import in.hisab.shared.RateLimiter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.UUID;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AssistantController {
    record Sentence(@NotBlank @Size(max = 300) String text, UUID lastPartyId) {
    }

    private final AssistantService service;

    private final CurrentBusiness business;
    private final RateLimiter limiter;

    AssistantController(AssistantService service, CurrentBusiness business, RateLimiter limiter) {
        this.service = service;
        this.business = business;
        this.limiter = limiter;
    }

    @PostMapping("/api/assistant/parse")
    Proposal parse(@Valid @RequestBody Sentence sentence) {
        // The AI model is expensive to run
        limiter.check("assistant:" + business.userId(), 30, Duration.ofMinutes(1));
        return service.propose(sentence.text(), sentence.lastPartyId());
    }
}
