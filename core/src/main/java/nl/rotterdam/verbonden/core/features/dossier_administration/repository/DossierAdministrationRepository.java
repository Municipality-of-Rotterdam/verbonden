package nl.rotterdam.verbonden.core.features.dossier_administration.repository;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierZoekResultaat;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

@Repository
public interface DossierAdministrationRepository extends JpaRepository<HuwelijksDossierEntity, Long> {

    Optional<HuwelijksDossierEntity> findByUuid(UUID uuid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM HuwelijksDossierEntity d WHERE d.uuid = :uuid")
    Optional<HuwelijksDossierEntity> lockByUuid(@Param("uuid") UUID uuid);

    @Query("SELECT DISTINCT d.behandelaar FROM HuwelijksDossierEntity d WHERE d.behandelaar IS NOT NULL ORDER BY d.behandelaar")
    List<String> findBehandelaars();

    boolean existsByPartners_BsnAndStatusIn(BurgerServiceNummer bsn, Collection<DossierStatus> statussen);

    @Query(value = """
            SELECT new nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierZoekResultaat(
                d.uuid,
                p1.bsn,
                p1.voornamen,
                p1.achternaam,
                p2.bsn,
                p2.voornamen,
                p2.achternaam,
                d.registratieType,
                d.huwelijkstype.soort,
                d.kanaal,
                d.aangemaaktOp,
                d.status,
                d.ingediendOp,
                d.behandelaar)
            FROM HuwelijksDossierEntity d
            LEFT JOIN HuwelijksDossiersPartnerEntity p1 ON p1.dossier = d AND p1.volgorde = 1
            LEFT JOIN HuwelijksDossiersPartnerEntity p2 ON p2.dossier = d AND p2.volgorde = 2
            WHERE (:behandelaarFilter = 'ALLE_DOSSIERS'
                OR (:behandelaarFilter = 'GEEN_BEHANDELAAR' AND d.behandelaar IS NULL)
                OR (:behandelaarFilter = 'ALLE_BEHANDELAARS' AND d.behandelaar IS NOT NULL)
                OR (:behandelaarFilter = 'SPECIFIEK' AND d.behandelaar = :behandelaar))
              AND (:zoekterm IS NULL OR :zoekterm = ''
               OR EXISTS (SELECT p FROM HuwelijksDossiersPartnerEntity p
                          WHERE p.dossier = d
                            AND (p.bsn LIKE CONCAT('%', :zoekterm, '%')
                                 OR p.buitenlandsPersoonsnummer LIKE CONCAT('%', :zoekterm, '%')
                                 OR LOWER(p.gekozenAchternaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))))
               OR LOWER(CAST(d.uuid AS String)) LIKE LOWER(CONCAT('%', :zoekterm, '%')))
            """,
            countQuery = """
            SELECT COUNT(d) FROM HuwelijksDossierEntity d
            WHERE (:behandelaarFilter = 'ALLE_DOSSIERS'
                OR (:behandelaarFilter = 'GEEN_BEHANDELAAR' AND d.behandelaar IS NULL)
                OR (:behandelaarFilter = 'ALLE_BEHANDELAARS' AND d.behandelaar IS NOT NULL)
                OR (:behandelaarFilter = 'SPECIFIEK' AND d.behandelaar = :behandelaar))
              AND (:zoekterm IS NULL OR :zoekterm = ''
               OR EXISTS (SELECT p FROM HuwelijksDossiersPartnerEntity p
                          WHERE p.dossier = d
                            AND (p.bsn LIKE CONCAT('%', :zoekterm, '%')
                                 OR p.buitenlandsPersoonsnummer LIKE CONCAT('%', :zoekterm, '%')
                                 OR LOWER(p.gekozenAchternaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))))
               OR LOWER(CAST(d.uuid AS String)) LIKE LOWER(CONCAT('%', :zoekterm, '%')))
            """)
    Page<DossierZoekResultaat> search(@Param("zoekterm") String zoekterm,
                                      @Param("behandelaarFilter") String behandelaarFilter,
                                      @Param("behandelaar") String behandelaar, Pageable pageable);

    @Query("""
            SELECT COUNT(d) FROM HuwelijksDossierEntity d
            WHERE (:behandelaarFilter = 'ALLE_DOSSIERS'
                OR (:behandelaarFilter = 'GEEN_BEHANDELAAR' AND d.behandelaar IS NULL)
                OR (:behandelaarFilter = 'ALLE_BEHANDELAARS' AND d.behandelaar IS NOT NULL)
                OR (:behandelaarFilter = 'SPECIFIEK' AND d.behandelaar = :behandelaar))
              AND (:zoekterm IS NULL OR :zoekterm = ''
               OR EXISTS (SELECT p FROM HuwelijksDossiersPartnerEntity p
                          WHERE p.dossier = d
                            AND (p.bsn LIKE CONCAT('%', :zoekterm, '%')
                                 OR p.buitenlandsPersoonsnummer LIKE CONCAT('%', :zoekterm, '%')
                                 OR LOWER(p.gekozenAchternaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))))
               OR LOWER(CAST(d.uuid AS String)) LIKE LOWER(CONCAT('%', :zoekterm, '%')))
            """)
    long countByZoekterm(@Param("zoekterm") String zoekterm,
                         @Param("behandelaarFilter") String behandelaarFilter,
                         @Param("behandelaar") String behandelaar);
}
