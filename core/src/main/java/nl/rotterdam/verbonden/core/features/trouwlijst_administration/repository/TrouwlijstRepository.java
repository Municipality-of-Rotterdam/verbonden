package nl.rotterdam.verbonden.core.features.trouwlijst_administration.repository;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain.TrouwlijstAfspraakDto;
import nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain.TrouwlijstPartnerGegevensDto;
import nl.rotterdam.verbonden.core.persistence.AfspraakEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@org.springframework.stereotype.Repository
public interface TrouwlijstRepository extends Repository<AfspraakEntity, Long> {

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain.TrouwlijstAfspraakDto(
                d.uuid, a.datum, a.startTijd, l.naam, d.registratieType, d.huwelijkstype.soort, d.taal, d.aantalBezoekers)
            FROM AfspraakEntity a
            JOIN a.locatie l
            JOIN a.dossier d
            WHERE a.datum BETWEEN :van AND :tot
              AND d.status IN :statussen
            ORDER BY a.datum, l.naam, a.startTijd
            """)
    List<TrouwlijstAfspraakDto> findByDatumBetweenAndStatusIn(@Param("van") LocalDate van,
                                                               @Param("tot") LocalDate tot,
                                                               @Param("statussen") Set<DossierStatus> statussen);

    /**
     * De partners van alle dossiers uit {@link #findByDatumBetweenAndStatusIn}, per dossier in volgorde.
     */
    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain.TrouwlijstPartnerGegevensDto(
                d.uuid, p.bsn, p.brpNaam, p.voornamen, p.achternaam, p.emailadres, p.telefoonnummer)
            FROM HuwelijksDossiersPartnerEntity p
            JOIN p.dossier d
            WHERE d.status IN :statussen
              AND d.id IN (SELECT a.dossier.id FROM AfspraakEntity a WHERE a.datum BETWEEN :van AND :tot)
            ORDER BY d.id, p.volgorde
            """)
    List<TrouwlijstPartnerGegevensDto> findPartnersByDatumBetweenAndStatusIn(@Param("van") LocalDate van,
                                                                             @Param("tot") LocalDate tot,
                                                                             @Param("statussen") Set<DossierStatus> statussen);
}
