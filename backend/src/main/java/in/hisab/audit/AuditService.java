package in.hisab.audit;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {
    private final JdbcClient jdbc;

    AuditService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Must run inside the same transaction as the change it records. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void ledgerEntryCreated(UUID businessId, UUID entryId, UUID userId) {
        jdbc.sql("""
                insert into audit_event
                  (business_id, entity_type, entity_id, action, new_values, performed_by)
                select e.business_id, 'LEDGER_ENTRY', e.id, 'CREATE', to_jsonb(e), :userId
                from ledger_entry e
                where e.business_id = :businessId and e.id = :entryId
                """)
                .param("userId", userId)
                .param("businessId", businessId)
                .param("entryId", entryId)
                .update();
    }
}
