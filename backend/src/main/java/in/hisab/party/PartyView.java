package in.hisab.party;

import java.util.UUID;

public record PartyView(UUID id, String name, String phone) {
    static PartyView of(Party p) {
        return new PartyView(p.getId(), p.getName(), p.getPhone());
    }
}
