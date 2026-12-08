package nl.rotterdam.verbonden.core.features.dossier_audit.repository;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.persistence.DossierAuditEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DossierAuditRepository extends JpaRepository<DossierAuditEntity, Long>,
        JpaSpecificationExecutor<DossierAuditEntity> {

    List<DossierAuditEntity> findByDossierUuidAndActie(UUID dossierUuid, AuditActie actie);

    long countByDossierUuid(UUID dossierUuid);

    /**
     * Wacht tot geen andere transactie meer aan de hash-keten schrijft, en houdt dat zo tot het einde van deze
     * transactie. Zo krijgt elke regel de hash van de regel die als laatste is vastgelegd, en volgen de ids de keten.
     */
    @Query(value = "SELECT count(*) FROM (SELECT pg_advisory_xact_lock(7385620214) ) AS slot", nativeQuery = true)
    long wachtOpHashKeten();

    /** De hash van de laatste regel; {@code null} als er geen regels zijn of de laatste nog geen hash heeft. */
    @Query("select a.hash from DossierAuditEntity a order by a.id desc limit 1")
    String laatsteHash();

    /** Een volgend deel van het auditlog, op volgorde van de keten, voor het controleren daarvan. */
    @Query("""
            select new nl.rotterdam.verbonden.core.features.dossier_audit.repository.AuditKetenRegel(
                a.id, a.dossierUuid, a.medewerker, a.actie, a.tijdstip, a.details, a.hash)
            from DossierAuditEntity a where a.id > :naId order by a.id""")
    List<AuditKetenRegel> volgendeRegels(long naId, Limit limit);
}
