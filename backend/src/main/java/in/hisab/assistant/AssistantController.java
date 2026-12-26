package in.hisab.assistant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AssistantController {
    record Sentence(@NotBlank @Size(max = 300) String text, UUID lastPartyId) {
    }

    private final AssistantService service;

    AssistantController(AssistantService service) {
        this.service = service;
    }

    @PostMapping("/api/assistant/parse")
    Proposal parse(@Valid @RequestBody Sentence sentence) {
        return service.propose(sentence.text(), sentence.lastPartyId());
    }
}
