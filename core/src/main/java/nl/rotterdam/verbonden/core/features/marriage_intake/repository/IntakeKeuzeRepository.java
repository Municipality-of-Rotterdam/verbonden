package nl.rotterdam.verbonden.core.features.marriage_intake.repository;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.HuwelijkstypeKeuze;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TrouwboekjeKeuzeDto;
import nl.rotterdam.verbonden.core.persistence.MarriageTypeEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * De huwelijkstypen en trouwboekjes waaruit een burger in de intake kiest.
 */
@Repository
public interface IntakeKeuzeRepository extends org.springframework.data.repository.Repository<MarriageTypeEntity, Long> {

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.marriage_intake.domain.HuwelijkstypeKeuze(
                t.id, t.soort, t.titel, t.prijs, t.tekst, t.active, l.id, l.naam)
            FROM MarriageTypeEntity t
            LEFT JOIN t.location tl
            LEFT JOIN tl.locatie l
            ORDER BY t.id
            """)
    List<HuwelijkstypeKeuze> findHuwelijkstypen();

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.marriage_intake.domain.TrouwboekjeKeuzeDto(
                t.id, t.naam, t.omschrijving, t.afbeelding, t.prijs)
            FROM TrouwboekjeEntity t
            WHERE t.active = true
              AND (t.startdatum IS NULL OR t.startdatum <= :vandaag)
              AND (t.einddatum IS NULL OR t.einddatum > :vandaag)
            ORDER BY t.naam
            """)
    List<TrouwboekjeKeuzeDto> findActieveTrouwboekjes(@Param("vandaag") LocalDate vandaag);
}
