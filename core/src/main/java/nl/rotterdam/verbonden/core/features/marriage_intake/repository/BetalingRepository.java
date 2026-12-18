package nl.rotterdam.verbonden.core.features.marriage_intake.repository;

import nl.rotterdam.verbonden.core.persistence.BetalingEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface BetalingRepository extends JpaRepository<BetalingEntity, Long> {

    /**
     * Vergrendelt de betaling ({@code select ... for update}) tot het einde van de transactie. Komt dezelfde uitslag
     * twee keer tegelijk binnen (een melding en een opvraging, of twee nodes), dan wacht de tweede en ziet hij daarna
     * dat de uitslag al verwerkt is.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<BetalingEntity> findByBetalingskenmerk(String betalingskenmerk);

    /**
     * De laatst gestarte betaalpoging van het dossier.
     */
    Optional<BetalingEntity> findFirstByDossier_UuidOrderByIdDesc(UUID dossierUuid);
}
