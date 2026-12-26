package in.hisab.party;

import in.hisab.business.CurrentBusiness;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PartyService {
    private final PartyRepository parties;
    private final CurrentBusiness business;

    PartyService(PartyRepository parties, CurrentBusiness business) {
        this.parties = parties;
        this.business = business;
    }

    @Transactional
    public PartyView create(String name, String phone) {
        String clean = name.strip().replaceAll("\\s+", " ");
        if (parties.existsByBusinessIdAndNameIgnoreCase(business.id(), clean)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Party already exists");
        }
        return PartyView.of(parties.save(new Party(business.id(), clean, phone)));
    }

    @Transactional(readOnly = true)
    public List<PartyView> list() {
        return parties.findByBusinessIdOrderByName(business.id())
                .stream().map(PartyView::of).toList();
    }

    /** True only if the party belongs to the current business. */
    @Transactional(readOnly = true)
    public boolean exists(UUID partyId) {
        return parties.existsByBusinessIdAndId(business.id(), partyId);
    }
}
