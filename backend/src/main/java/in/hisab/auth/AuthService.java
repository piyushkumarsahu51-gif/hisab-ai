package in.hisab.auth;

import in.hisab.business.AuthUser;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class AuthService {
    private static final Logger LOG = LoggerFactory.getLogger(AuthService.class);

    private record Account(AuthUser user, String passwordHash) {
    }

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final String inviteCode;
    // Compared when the phone is unknown, so both failures take the same time
    private final String unusedHash;

    AuthService(JdbcClient jdbc, PasswordEncoder passwords,
                @Value("${hisab.signup.invite-code:}") String inviteCode) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.inviteCode = inviteCode;
        this.unusedHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    AuthUser register(String phone, String password, String name, String businessName,
                      String code) {
        checkInvite(code);
        checkLength(password);
        UUID userId = jdbc.sql("""
                        insert into app_user (phone, name, password_hash)
                        values (:phone, :name, :hash)
                        on conflict (phone) do nothing
                        returning id
                        """)
                .param("phone", phone)
                .param("name", name.strip())
                .param("hash", passwords.encode(password))
                .query(UUID.class)
                .optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "This mobile number already has an account"));
        UUID businessId = jdbc.sql("insert into business (name) values (:name) returning id")
                .param("name", businessName.strip())
                .query(UUID.class)
                .single();
        jdbc.sql("""
                        insert into business_member (business_id, user_id, role)
                        values (:businessId, :userId, 'OWNER')
                        """)
                .param("businessId", businessId)
                .param("userId", userId)
                .update();
        LOG.info("New account {}", userId);
        return new AuthUser(userId, businessId, name.strip(), businessName.strip());
    }

    @Transactional(readOnly = true)
    AuthUser login(String phone, String password) {
        checkLength(password);
        Optional<Account> account = jdbc.sql("""
                        select u.id, u.name, u.password_hash, b.id as business_id,
                               b.name as business_name
                        from app_user u
                        join business_member m on m.user_id = u.id
                        join business b on b.id = m.business_id
                        where u.phone = :phone
                        order by b.created_at
                        limit 1
                        """)
                .param("phone", phone)
                .query((rs, n) -> new Account(new AuthUser(
                        rs.getObject("id", UUID.class),
                        rs.getObject("business_id", UUID.class),
                        rs.getString("name"),
                        rs.getString("business_name")), rs.getString("password_hash")))
                .optional();
        String hash = account.map(Account::passwordHash).orElse(unusedHash);
        if (!passwords.matches(password, hash) || account.isEmpty()) {
            LOG.warn("Failed sign-in");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Wrong mobile number or password");
        }
        return account.get().user();
    }

    @Transactional
    void changePassword(UUID userId, String current, String next) {
        checkLength(current);
        checkLength(next);
        String hash = jdbc.sql("select password_hash from app_user where id = :id")
                .param("id", userId)
                .query(String.class)
                .single();
        if (!passwords.matches(current, hash)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is wrong");
        }
        jdbc.sql("update app_user set password_hash = :hash where id = :id")
                .param("hash", passwords.encode(next))
                .param("id", userId)
                .update();
        LOG.info("Password changed for {}", userId);
    }

    /** No invite code configured means nobody can register. */
    private void checkInvite(String code) {
        if (inviteCode.isBlank() || !MessageDigest.isEqual(
                inviteCode.getBytes(StandardCharsets.UTF_8),
                code.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Wrong invite code");
        }
    }

    /** BCrypt reads only the first 72 bytes. */
    private static void checkLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
    }
}
