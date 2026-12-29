package nl.rotterdam.verbonden.core.features.marriage_intake.repository;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.LocatieDatum;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PlanningBeschikbaarheid;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PlanningLocatie;
import nl.rotterdam.verbonden.core.persistence.TrouwlocatieEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * Wat de planning van locaties, beschikbaarheden en niet-beschikbare dagen nodig heeft om vrije tijdsloten te bepalen.
 */
@Repository
public interface PlanningRepository extends org.springframework.data.repository.Repository<TrouwlocatieEntity, Long> {

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.marriage_intake.domain.PlanningLocatie(l.id, l.vrijeLocatie)
            FROM TrouwlocatieEntity l
            ORDER BY l.id
            """)
    List<PlanningLocatie> findLocaties();

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.marriage_intake.domain.PlanningBeschikbaarheid(
                b.locatie.id, b.dagVanDeWeek, b.startTijd, b.eindTijd, b.duurInMinuten, b.prijs,
                b.ingangsdatum, b.einddatum)
            FROM LocatieBeschikbaarheidEntity b
            WHERE b.locatie.id IN :locatieIds
              AND b.ceremonieSoort = :ceremonieSoort
              AND b.ingangsdatum <= :tot
              AND b.einddatum >= :van
            ORDER BY b.id
            """)
    List<PlanningBeschikbaarheid> findBeschikbaarheden(@Param("locatieIds") Collection<Long> locatieIds,
                                                       @Param("ceremonieSoort") CeremonieSoort ceremonieSoort,
                                                       @Param("van") LocalDate van,
                                                       @Param("tot") LocalDate tot);

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.marriage_intake.domain.LocatieDatum(d.locatie.id, d.datum)
            FROM LocatieNietBeschikbareDagEntity d
            WHERE d.locatie.id IN :locatieIds
              AND d.datum BETWEEN :van AND :tot
            """)
    List<LocatieDatum> findNietBeschikbareDagen(@Param("locatieIds") Collection<Long> locatieIds,
                                                @Param("van") LocalDate van,
                                                @Param("tot") LocalDate tot);

    /**
     * Wacht tot geen andere transactie een tijdslot op deze dag boekt, en houdt de dag vast tot het einde van de
     * transactie. Eén lock per dag, voor alle locaties samen: een boeking kan uit meer locaties kiezen, en met één
     * lock kunnen twee boekingen niet op elkaar blijven wachten.
     *
     * @param soortLock onderscheidt deze lock van andere advisory locks in dezelfde database
     * @param dag       de datum als aantal dagen sinds 1970-01-01
     */
    @Query(nativeQuery = true, value = "SELECT CAST(pg_advisory_xact_lock(:soortLock, :dag) AS text)")
    String lockDag(@Param("soortLock") int soortLock, @Param("dag") int dag);
}
