package in.hisab.audit;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Must run inside the same transaction as the change it records. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class AuditService {
    private final JdbcClient jdbc;

    AuditService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void ledgerEntryCreated(UUID businessId, UUID entryId, UUID userId) {
        record("CREATE", "null::jsonb", businessId, entryId, userId);
    }

    /** Call after the entry has been marked VOIDED. Only its status changed. */
    public void ledgerEntryVoided(UUID businessId, UUID entryId, UUID userId) {
        record("VOID", "to_jsonb(e) || '{\"status\":\"ACTIVE\"}'::jsonb",
                businessId, entryId, userId);
    }

    // oldValues is one of the fixed SQL snippets above, never user input
    private void record(String action, String oldValues,
                        UUID businessId, UUID entryId, UUID userId) {
        jdbc.sql("""
                insert into audit_event (business_id, entity_type, entity_id,
                    action, old_values, new_values, performed_by)
                select e.business_id, 'LEDGER_ENTRY', e.id,
                    :action, %s, to_jsonb(e), :userId
                from ledger_entry e
                where e.business_id = :businessId and e.id = :entryId
                """.formatted(oldValues))
                .param("action", action)
                .param("userId", userId)
                .param("businessId", businessId)
                .param("entryId", entryId)
                .update();
    }
}
