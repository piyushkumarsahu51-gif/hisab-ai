package in.hisab.ledger;

import in.hisab.audit.AuditService;
import in.hisab.business.CurrentBusiness;
import in.hisab.party.PartyService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LedgerService {
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private static final org.slf4j.Logger LOG =
            org.slf4j.LoggerFactory.getLogger(LedgerService.class);

    private final LedgerRepository ledger;
    private final PartyService parties;
    private final AuditService audit;
    private final CurrentBusiness business;

    LedgerService(LedgerRepository ledger, PartyService parties,
                  AuditService audit, CurrentBusiness business) {
        this.ledger = ledger;
        this.parties = parties;
        this.audit = audit;
        this.business = business;
    }

    /** The entry and its audit record are saved together, or not at all. */
    @Transactional
    public EntryView create(UUID idempotencyKey, NewEntry entry) {
        validate(entry);
        LocalDate date = entry.entryDate() != null ? entry.entryDate() : LocalDate.now(INDIA);

        Optional<UUID> id = ledger.insert(
                business.id(), business.userId(), idempotencyKey, entry, date, null);
        if (id.isPresent()) {
            audit.ledgerEntryCreated(business.id(), id.get(), business.userId());
            LOG.info("Saved {} entry {}", entry.entryType(), id.get());
            return ledger.byId(business.id(), id.get());
        }

        EntryView saved = ledger.byKey(business.id(), idempotencyKey);
        if (!sameAs(saved, entry)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This key was already used for a different entry");
        }
        return saved;
    }

    /** Voids the old entry and adds a replacement, all or nothing. */
    @Transactional
    public EntryView correct(UUID entryId, UUID idempotencyKey, NewEntry change) {
        validate(change);
        EntryView old = find(entryId);
        // A correction without a date keeps the original date
        NewEntry entry = new NewEntry(change.entryType(), change.paymentMode(),
                change.partyId(), change.amount(),
                change.entryDate() != null ? change.entryDate() : old.entryDate(),
                change.description());

        if (!ledger.voidActive(business.id(), entryId)) {
            if (ledger.isReplacement(business.id(), idempotencyKey, entryId)) {
                EntryView saved = ledger.byKey(business.id(), idempotencyKey);
                if (sameAs(saved, entry)) {
                    return saved;
                }
            }
            throw conflict("This entry was already changed");
        }
        audit.ledgerEntryVoided(business.id(), entryId, business.userId());

        UUID newId = ledger.insert(business.id(), business.userId(), idempotencyKey,
                        entry, entry.entryDate(), entryId)
                .orElseThrow(() -> conflict("This key was already used"));
        audit.ledgerEntryCreated(business.id(), newId, business.userId());
        return ledger.byId(business.id(), newId);
    }

    /** Cancels an entry without deleting it. Safe to repeat. */
    @Transactional
    public void cancel(UUID entryId) {
        find(entryId);
        if (ledger.voidActive(business.id(), entryId)) {
            audit.ledgerEntryVoided(business.id(), entryId, business.userId());
            LOG.info("Cancelled entry {}", entryId);
        }
    }

    private EntryView find(UUID entryId) {
        return ledger.find(business.id(), entryId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Entry not found"));
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    @Transactional(readOnly = true)
    public List<EntryView> recent() {
        return ledger.recent(business.id());
    }

    @Transactional(readOnly = true)
    public List<BalanceView> balances() {
        return ledger.balances(business.id());
    }

    @Transactional(readOnly = true)
    public BigDecimal total(String type, UUID partyId, LocalDate from, LocalDate to) {
        return ledger.total(business.id(), type, partyId, from, to);
    }

    /** Latest active entry; a null type or party means any. */
    @Transactional(readOnly = true)
    public Optional<EntryView> last(String type, UUID partyId) {
        return ledger.last(business.id(), type, partyId);
    }

    @Transactional(readOnly = true)
    public List<EntryView> history(UUID partyId) {
        return ledger.history(business.id(), partyId);
    }

    private void validate(NewEntry e) {
        EntryTypeRule rule = ledger.rule(e.entryType())
                .orElseThrow(() -> bad("Unknown entry type"));
        boolean credit = "CREDIT".equals(e.paymentMode());

        if (rule.needsPaymentMode() != (e.paymentMode() != null)) {
            throw bad(rule.needsPaymentMode()
                    ? "Payment mode is required" : "Payment mode is not allowed");
        }
        if (credit && !rule.allowsCredit()) {
            throw bad("Udhaar is not allowed for this entry type");
        }
        if ((rule.needsParty() || credit) && e.partyId() == null) {
            throw bad("Party is required");
        }
        if (e.partyId() != null && !parties.exists(e.partyId())) {
            throw bad("Party not found");
        }
        if (e.entryDate() != null && e.entryDate().isAfter(LocalDate.now(INDIA))) {
            throw bad("Date cannot be in the future");
        }
    }

    private static boolean sameAs(EntryView saved, NewEntry e) {
        return saved.entryType().equals(e.entryType())
                && Objects.equals(saved.paymentMode(), e.paymentMode())
                && Objects.equals(saved.partyId(), e.partyId())
                && saved.amount().compareTo(e.amount()) == 0
                && (e.entryDate() == null || saved.entryDate().equals(e.entryDate()));
    }

    private static ResponseStatusException bad(String message) {
        LOG.warn("Entry rejected: {}", message);
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
