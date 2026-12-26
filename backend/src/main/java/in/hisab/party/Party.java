package in.hisab.party;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "party")
class Party {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "business_id", nullable = false, updatable = false)
    private UUID businessId;

    @Column(nullable = false)
    private String name;

    private String phone;

    protected Party() {
    }

    Party(UUID businessId, String name, String phone) {
        this.businessId = businessId;
        this.name = name;
        this.phone = phone;
    }

    UUID getId() { return id; }
    String getName() { return name; }
    String getPhone() { return phone; }
}
