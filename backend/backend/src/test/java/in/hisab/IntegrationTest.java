package in.hisab;

import java.util.TimeZone;
import org.springframework.boot.test.context.SpringBootTest;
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
}
