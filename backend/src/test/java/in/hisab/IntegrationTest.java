package in.hisab;

import in.hisab.business.AuthUser;
import java.util.List;
import java.util.TimeZone;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** Runs against the hisab_test database. Every test is rolled back. */
@SpringBootTest(properties =
        "spring.datasource.url=jdbc:postgresql://localhost:5432/hisab_test")
@ActiveProfiles("dev")
@Transactional
public abstract class IntegrationTest {
    static {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    /** Service tests run as the seeded dev user. */
    @BeforeEach
    void signInDevUser() {
        AuthUser user = new AuthUser(
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                UUID.fromString("00000000-0000-0000-0000-000000000002"),
                "Dev User", "Sharma General Store");
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }
}
