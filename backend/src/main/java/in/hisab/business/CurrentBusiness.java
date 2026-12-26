package in.hisab.business;

import java.util.UUID;

/** The logged-in user and their business. Never take these from the request body. */
public interface CurrentBusiness {
    UUID id();

    UUID userId();
}
