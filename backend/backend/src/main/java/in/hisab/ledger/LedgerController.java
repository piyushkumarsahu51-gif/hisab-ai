package in.hisab.ledger;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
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

    @PutMapping("/entries/{id}")
    EntryView correct(@PathVariable("id") UUID id,
                      @RequestHeader("Idempotency-Key") UUID key,
                      @Valid @RequestBody NewEntry entry) {
        return service.correct(id, key, entry);
    }

    @DeleteMapping("/entries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable("id") UUID id) {
        service.cancel(id);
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
