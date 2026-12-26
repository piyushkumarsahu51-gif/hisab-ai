package in.hisab.party;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Every query here must be limited by businessId. */
interface PartyRepository extends JpaRepository<Party, UUID> {
    List<Party> findByBusinessIdOrderByName(UUID businessId);

    boolean existsByBusinessIdAndNameIgnoreCase(UUID businessId, String name);

    boolean existsByBusinessIdAndId(UUID businessId, UUID id);
}
