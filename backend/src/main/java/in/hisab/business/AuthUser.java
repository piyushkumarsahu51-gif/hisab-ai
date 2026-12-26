package in.hisab.business;

import java.io.Serializable;
import java.util.UUID;

/** Who is signed in. Kept in the server session, never sent by the browser. */
public record AuthUser(UUID userId, UUID businessId, String name, String businessName)
        implements Serializable {
}
