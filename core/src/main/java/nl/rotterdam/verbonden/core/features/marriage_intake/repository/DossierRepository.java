package nl.rotterdam.verbonden.core.features.marriage_intake.repository;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DossierRepository extends JpaRepository<HuwelijksDossierEntity, Long> {

    Optional<HuwelijksDossierEntity> findByUuid(UUID uuid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from HuwelijksDossierEntity d where d.uuid = :uuid")
    Optional<HuwelijksDossierEntity> findByUuidVoorBabsWijziging(UUID uuid);

    /**
     * Een BSN heeft hoogstens één dossier met een status uit {@link DossierStatus#ACTIEF}; afgesloten dossiers
     * blijven bewaard en komen dus vaker voor.
     */
    Optional<HuwelijksDossierEntity> findByPartners_BsnAndStatusIn(BurgerServiceNummer bsn,
                                                                    Collection<DossierStatus> statussen);
}
