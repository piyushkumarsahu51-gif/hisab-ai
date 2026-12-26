package in.hisab.party;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/parties")
class PartyController {
    private final PartyService service;

    PartyController(PartyService service) {
        this.service = service;
    }

    record CreateParty(@NotBlank @Size(max = 120) String name,
                       @Size(max = 20) String phone) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PartyView create(@Valid @RequestBody CreateParty request) {
        return service.create(request.name(), request.phone());
    }

    @GetMapping
    List<PartyView> list() {
        return service.list();
    }
}
