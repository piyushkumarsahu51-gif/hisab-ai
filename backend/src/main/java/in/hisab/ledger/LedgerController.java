package in.hisab.ledger;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class LedgerController {
    private final LedgerService service;

    LedgerController(LedgerService service) {
        this.service = service;
    }

    @PostMapping("/entries")
    @ResponseStatus(HttpStatus.CREATED)
    EntryView create(@RequestHeader("Idempotency-Key") UUID key,
                     @Valid @RequestBody NewEntry entry) {
        return service.create(key, entry);
    }

    @GetMapping("/entries")
    List<EntryView> recent() {
        return service.recent();
    }

    @GetMapping("/balances")
    List<BalanceView> balances() {
        return service.balances();
    }
}
