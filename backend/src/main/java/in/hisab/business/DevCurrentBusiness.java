package in.hisab.business;

import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Fixed business and user until login is built. Active only in the dev profile. */
@Component
@Profile("dev")
class DevCurrentBusiness implements CurrentBusiness {
    @Override
    public UUID id() {
        return UUID.fromString("00000000-0000-0000-0000-000000000002");
    }

    @Override
    public UUID userId() {
        return UUID.fromString("00000000-0000-0000-0000-000000000001");
    }
}
