package in.hisab.ledger;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Every ledger query here must be limited by businessId. */
@Repository
class LedgerRepository {
    private static final String COLUMNS =
            "id, entry_type, payment_mode, party_id, amount, entry_date, description";

    private final JdbcClient jdbc;

    LedgerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<EntryTypeRule> rule(String code) {
        return jdbc.sql("select * from entry_type where code = :code")
                .param("code", code)
                .query((rs, n) -> new EntryTypeRule(
                        rs.getObject("credit_sign") != null,
                        rs.getBoolean("needs_payment_mode"),
                        rs.getBoolean("needs_party")))
                .optional();
    }

    /** Empty when this idempotency key was already used. */
    Optional<UUID> insert(UUID businessId, UUID userId, UUID key, NewEntry e, LocalDate date,
                          UUID replacesId) {
        return jdbc.sql("""
                insert into ledger_entry (business_id, party_id, entry_type, payment_mode,
                    amount, entry_date, description, idempotency_key, created_by, replaces_id)
                values (:businessId, :partyId, :entryType, :paymentMode,
                    :amount, :entryDate, :description, :key, :userId, :replacesId)
                on conflict (business_id, idempotency_key) do nothing
                returning id
                """)
                .param("businessId", businessId)
                .param("partyId", e.partyId(), Types.OTHER)
                .param("entryType", e.entryType())
                .param("paymentMode", e.paymentMode(), Types.VARCHAR)
                .param("amount", e.amount())
                .param("entryDate", date)
                .param("description", e.description(), Types.VARCHAR)
                .param("key", key)
                .param("userId", userId)
                .param("replacesId", replacesId, Types.OTHER)
                .query((rs, n) -> rs.getObject("id", UUID.class))
                .optional();
    }

    Optional<EntryView> find(UUID businessId, UUID id) {
        return jdbc.sql("select " + COLUMNS
                        + " from ledger_entry where business_id = :businessId and id = :id")
                .param("businessId", businessId)
                .param("id", id)
                .query((rs, n) -> map(rs))
                .optional();
    }

    /** False if the entry was already voided. */
    boolean voidActive(UUID businessId, UUID id) {
        return jdbc.sql("update ledger_entry set status = 'VOIDED'"
                        + " where business_id = :businessId and id = :id and status = 'ACTIVE'")
                .param("businessId", businessId)
                .param("id", id)
                .update() == 1;
    }

    /** True if this key already created the replacement for this entry. */
    boolean isReplacement(UUID businessId, UUID key, UUID oldId) {
        return jdbc.sql("select count(*) from ledger_entry where business_id = :businessId"
                        + " and idempotency_key = :key and replaces_id = :oldId")
                .param("businessId", businessId)
                .param("key", key)
                .param("oldId", oldId)
                .query(Long.class)
                .single() == 1;
    }

    EntryView byId(UUID businessId, UUID id) {
        return jdbc.sql("select " + COLUMNS
                        + " from ledger_entry where business_id = :businessId and id = :id")
                .param("businessId", businessId)
                .param("id", id)
                .query((rs, n) -> map(rs))
                .single();
    }

    EntryView byKey(UUID businessId, UUID key) {
        return jdbc.sql("select " + COLUMNS + " from ledger_entry"
                        + " where business_id = :businessId and idempotency_key = :key")
                .param("businessId", businessId)
                .param("key", key)
                .query((rs, n) -> map(rs))
                .single();
    }

    List<EntryView> recent(UUID businessId) {
        return jdbc.sql("select " + COLUMNS + " from ledger_entry"
                        + " where business_id = :businessId and status = 'ACTIVE'"
                        + " order by entry_date desc, created_at desc limit 100")
                .param("businessId", businessId)
                .query((rs, n) -> map(rs))
                .list();
    }

    List<BalanceView> balances(UUID businessId) {
        return jdbc.sql("""
                select p.id, p.name,
                       sum(e.amount * case when e.payment_mode = 'CREDIT'
                           then coalesce(t.credit_sign, 0) else t.balance_sign end) as balance
                from ledger_entry e
                join entry_type t on t.code = e.entry_type
                join party p on p.business_id = e.business_id and p.id = e.party_id
                where e.business_id = :businessId and e.status = 'ACTIVE'
                group by p.id, p.name
                order by p.name
                """)
                .param("businessId", businessId)
                .query((rs, n) -> new BalanceView(rs.getObject("id", UUID.class),
                        rs.getString("name"), rs.getBigDecimal("balance")))
                .list();
    }

    BigDecimal total(UUID businessId, String type, UUID partyId, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                select coalesce(sum(amount), 0) from ledger_entry
                where business_id = :businessId and status = 'ACTIVE' and entry_type = :type
                  and (cast(:partyId as uuid) is null or party_id = :partyId)
                  and entry_date between :from and :to
                """)
                .param("businessId", businessId)
                .param("type", type)
                .param("partyId", partyId, Types.OTHER)
                .param("from", from)
                .param("to", to)
                .query(BigDecimal.class)
                .single();
    }

    Optional<EntryView> last(UUID businessId, String type, UUID partyId) {
        return jdbc.sql("select " + COLUMNS + " from ledger_entry"
                        + " where business_id = :businessId and status = 'ACTIVE'"
                        + " and (cast(:type as text) is null or entry_type = :type)"
                        + " and (cast(:partyId as uuid) is null or party_id = :partyId)"
                        + " order by entry_date desc, created_at desc limit 1")
                .param("businessId", businessId)
                .param("type", type, Types.VARCHAR)
                .param("partyId", partyId, Types.OTHER)
                .query((rs, n) -> map(rs))
                .optional();
    }

    /** Newest first; a null party means every party. */
    List<EntryView> history(UUID businessId, UUID partyId) {
        return jdbc.sql("select " + COLUMNS + " from ledger_entry"
                        + " where business_id = :businessId and status = 'ACTIVE'"
                        + " and (cast(:partyId as uuid) is null or party_id = :partyId)"
                        + " order by entry_date desc, created_at desc limit 20")
                .param("businessId", businessId)
                .param("partyId", partyId, Types.OTHER)
                .query((rs, n) -> map(rs))
                .list();
    }

    private static EntryView map(ResultSet rs) throws SQLException {
        return new EntryView(rs.getObject("id", UUID.class), rs.getString("entry_type"),
                rs.getString("payment_mode"), rs.getObject("party_id", UUID.class),
                rs.getBigDecimal("amount"), rs.getObject("entry_date", LocalDate.class),
                rs.getString("description"));
    }
}
