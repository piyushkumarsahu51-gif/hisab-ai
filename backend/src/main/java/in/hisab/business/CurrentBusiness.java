package in.hisab.business;

import java.util.UUID;

/** The business of the logged-in user. Never take this from the request body. */
public interface CurrentBusiness {
    UUID id();
}
