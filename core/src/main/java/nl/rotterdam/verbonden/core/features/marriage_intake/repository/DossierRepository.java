package nl.rotterdam.verbonden.core.features.marriage_intake.repository;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DossierRepository extends JpaRepository<HuwelijksDossierEntity, Long> {

    /**
     * Haalt ook de locatie, de vrije trouwlocatie en het huwelijkstype met zijn vaste locatie op: de planning heeft
     * die allemaal nodig, en zo kost dat geen losse query per relatie.
     */
    @EntityGraph(attributePaths = {"locatie", "vrijeTrouwlocatie", "huwelijkstype.location.locatie"})
    Optional<HuwelijksDossierEntity> findByUuid(UUID uuid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM HuwelijksDossierEntity d WHERE d.uuid = :uuid")
    Optional<HuwelijksDossierEntity> lockByUuid(@Param("uuid") UUID uuid);

    boolean existsByHuwelijkstype_Id(long id);

    /**
     * Een BSN heeft hoogstens één dossier met een status uit {@link DossierStatus#ACTIEVE_STATUSSEN}; afgesloten dossiers
     * blijven bewaard en komen dus vaker voor.
     */
    Optional<HuwelijksDossierEntity> findByPartners_BsnAndStatusIn(BurgerServiceNummer bsn,
                                                                    Collection<DossierStatus> statussen);
}
