package nl.rotterdam.verbonden.core.features.dossier_administration.repository;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierOverzichtDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierZoekResultaat;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DossierAdministrationRepository extends JpaRepository<HuwelijksDossierEntity, Long> {

    Optional<HuwelijksDossierEntity> findByUuid(UUID uuid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM HuwelijksDossierEntity d WHERE d.uuid = :uuid")
    Optional<HuwelijksDossierEntity> lockByUuid(@Param("uuid") UUID uuid);

    @Query("SELECT DISTINCT d.behandelaar FROM HuwelijksDossierEntity d WHERE d.behandelaar IS NOT NULL ORDER BY d.behandelaar")
    List<String> findBehandelaars();

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailGetuigeDto(
                g.volgnummer, g.naam, g.voornamen, g.achternaam, g.geboortedatum, g.postcode, g.woonplaats,
                g.land, g.bsn)
            FROM GetuigeEntity g
            WHERE g.dossier.id = :dossierId
            ORDER BY g.volgnummer
            """)
    List<DetailGetuigeDto> findGetuigen(@Param("dossierId") long dossierId);

    /** Met het aantal verzendpogingen en het tijdstip van de laatste poging. */
    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierMailDto(
                m.id, m.type, m.onderwerp, m.ontvanger, m.status, m.aangemaaktOp,
                SIZE(m.pogingen),
                (SELECT p.tijdstip FROM DossierMailPogingEntity p
                 WHERE p.mail = m
                   AND p.volgnummer = (SELECT MAX(p2.volgnummer) FROM DossierMailPogingEntity p2 WHERE p2.mail = m)),
                m.volgendePogingOp)
            FROM DossierMailEntity m
            WHERE m.dossier.uuid = :dossierUuid
            ORDER BY m.aangemaaktOp DESC, m.id DESC
            """)
    List<ListDossierMailDto> findMails(@Param("dossierUuid") UUID dossierUuid);

    Optional<HuwelijksDossierEntity> findByDossiernummer(String dossiernummer);

    boolean existsByPartners_BsnAndStatusIn(BurgerServiceNummer bsn, Collection<DossierStatus> statussen);

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierOverzichtDto(
                d.uuid, d.dossiernummer, d.aangemaaktOp, d.ingediendOp, d.status)
            FROM HuwelijksDossierEntity d
            ORDER BY d.aangemaaktOp desc, d.id desc
            """)
    List<DossierOverzichtDto> findOverzicht();

    @Query(value = """
            SELECT new nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierZoekResultaat(
                d.uuid,
                d.dossiernummer,
                p1.bsn,
                p1.brpNaam,
                p1.voornamen,
                p1.achternaam,
                p2.bsn,
                p2.brpNaam,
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
            WHERE (:kanaal IS NULL OR d.kanaal = :kanaal)
              AND (:behandelaarFilter = 'ALLE_DOSSIERS'
                OR (:behandelaarFilter = 'GEEN_BEHANDELAAR' AND d.behandelaar IS NULL)
                OR (:behandelaarFilter = 'ALLE_BEHANDELAARS' AND d.behandelaar IS NOT NULL)
                OR (:behandelaarFilter = 'SPECIFIEK' AND d.behandelaar = :behandelaar))
              AND (:zoekterm IS NULL OR :zoekterm = ''
               OR EXISTS (SELECT p FROM HuwelijksDossiersPartnerEntity p
                          WHERE p.dossier = d
                            AND (p.bsn LIKE CONCAT('%', :zoekterm, '%')
                                 OR p.buitenlandsPersoonsnummer LIKE CONCAT('%', :zoekterm, '%')
                                 OR LOWER(p.gekozenAchternaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))
                                 OR LOWER(p.brpNaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))
                                 OR LOWER(p.achternaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))))
               OR LOWER(d.dossiernummer) LIKE LOWER(CONCAT('%', :zoekterm, '%'))
               OR LOWER(CAST(d.uuid AS String)) LIKE LOWER(CONCAT('%', :zoekterm, '%')))
            """)
    /**
     * Eén pagina van de dossierslijst. Geeft bewust een {@code List} en geen {@code Page}: dan voert Spring Data
     * geen telquery uit. Het aantal komt uit {@link #countByZoekterm(String, AanmaakKanaal, String, String)}.
     *
     * @param kanaal            alleen dossiers van dit kanaal, of {@code null} voor alle kanalen
     * @param behandelaarFilter de naam van een {@code BehandelaarFilter}
     * @param behandelaar       de behandelaar bij {@code BehandelaarFilter.SPECIFIEK}
     */
    List<DossierZoekResultaat> search(@Param("zoekterm") String zoekterm, @Param("kanaal") AanmaakKanaal kanaal,
                                      @Param("behandelaarFilter") String behandelaarFilter,
                                      @Param("behandelaar") String behandelaar, Pageable pageable);

    @Query("""
            SELECT COUNT(d) FROM HuwelijksDossierEntity d
            WHERE (:kanaal IS NULL OR d.kanaal = :kanaal)
              AND (:behandelaarFilter = 'ALLE_DOSSIERS'
                OR (:behandelaarFilter = 'GEEN_BEHANDELAAR' AND d.behandelaar IS NULL)
                OR (:behandelaarFilter = 'ALLE_BEHANDELAARS' AND d.behandelaar IS NOT NULL)
                OR (:behandelaarFilter = 'SPECIFIEK' AND d.behandelaar = :behandelaar))
              AND (:zoekterm IS NULL OR :zoekterm = ''
               OR EXISTS (SELECT p FROM HuwelijksDossiersPartnerEntity p
                          WHERE p.dossier = d
                            AND (p.bsn LIKE CONCAT('%', :zoekterm, '%')
                                 OR p.buitenlandsPersoonsnummer LIKE CONCAT('%', :zoekterm, '%')
                                 OR LOWER(p.gekozenAchternaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))
                                 OR LOWER(p.brpNaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))
                                 OR LOWER(p.achternaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))))
               OR LOWER(d.dossiernummer) LIKE LOWER(CONCAT('%', :zoekterm, '%'))
               OR LOWER(CAST(d.uuid AS String)) LIKE LOWER(CONCAT('%', :zoekterm, '%')))
            """)
    long countByZoekterm(@Param("zoekterm") String zoekterm, @Param("kanaal") AanmaakKanaal kanaal,
                         @Param("behandelaarFilter") String behandelaarFilter,
                         @Param("behandelaar") String behandelaar);
}
