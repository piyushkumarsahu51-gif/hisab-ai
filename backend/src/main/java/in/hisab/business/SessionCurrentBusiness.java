package in.hisab.business;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** The business of the signed-in user. */
@Component
class SessionCurrentBusiness implements CurrentBusiness {
    @Override
    public UUID id() {
        return user().businessId();
    }

    @Override
    public UUID userId() {
        return user().userId();
    }

    private static AuthUser user() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthUser user) {
            return user;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in");
    }
}
