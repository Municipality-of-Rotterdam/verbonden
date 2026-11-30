package nl.rotterdam.verbonden.core.features.dossier_administration.repository;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossierEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DossierAdministrationRepository extends JpaRepository<HuwelijksDossierEntity, Long> {

    Optional<HuwelijksDossierEntity> findByUuid(UUID uuid);

    boolean existsByPartners_BsnAndStatusIn(BurgerServiceNummer bsn, Collection<DossierStatus> statussen);

    @Query(value = """
            SELECT new nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierDto(
                d.uuid,
                (SELECT p1.bsn FROM HuwelijksDossiersPartnerEntity p1 WHERE p1.dossier = d AND p1.volgorde = 1),
                (SELECT p2.bsn FROM HuwelijksDossiersPartnerEntity p2 WHERE p2.dossier = d AND p2.volgorde = 2),
                (SELECT p3.buitenlandsPersoonsnummer FROM HuwelijksDossiersPartnerEntity p3 WHERE p3.dossier = d AND p3.volgorde = 2),
                d.registratieType,
                d.huwelijkstype.soort,
                d.kanaal,
                d.aangemaaktOp,
                d.status,
                d.ingediendOp)
            FROM HuwelijksDossierEntity d
            WHERE :zoekterm IS NULL OR :zoekterm = ''
               OR EXISTS (SELECT p FROM HuwelijksDossiersPartnerEntity p
                          WHERE p.dossier = d
                            AND (p.bsn LIKE CONCAT('%', :zoekterm, '%')
                                 OR p.buitenlandsPersoonsnummer LIKE CONCAT('%', :zoekterm, '%')
                                 OR LOWER(p.gekozenAchternaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))))
               OR LOWER(CAST(d.uuid AS String)) LIKE LOWER(CONCAT('%', :zoekterm, '%'))
            """,
            countQuery = """
            SELECT COUNT(d) FROM HuwelijksDossierEntity d
            WHERE :zoekterm IS NULL OR :zoekterm = ''
               OR EXISTS (SELECT p FROM HuwelijksDossiersPartnerEntity p
                          WHERE p.dossier = d
                            AND (p.bsn LIKE CONCAT('%', :zoekterm, '%')
                                 OR p.buitenlandsPersoonsnummer LIKE CONCAT('%', :zoekterm, '%')
                                 OR LOWER(p.gekozenAchternaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))))
               OR LOWER(CAST(d.uuid AS String)) LIKE LOWER(CONCAT('%', :zoekterm, '%'))
            """)
    Page<ListDossierDto> search(@Param("zoekterm") String zoekterm, Pageable pageable);

    @Query("""
            SELECT COUNT(d) FROM HuwelijksDossierEntity d
            WHERE :zoekterm IS NULL OR :zoekterm = ''
               OR EXISTS (SELECT p FROM HuwelijksDossiersPartnerEntity p
                          WHERE p.dossier = d
                            AND (p.bsn LIKE CONCAT('%', :zoekterm, '%')
                                 OR p.buitenlandsPersoonsnummer LIKE CONCAT('%', :zoekterm, '%')
                                 OR LOWER(p.gekozenAchternaam) LIKE LOWER(CONCAT('%', :zoekterm, '%'))))
               OR LOWER(CAST(d.uuid AS String)) LIKE LOWER(CONCAT('%', :zoekterm, '%'))
            """)
    long countByZoekterm(@Param("zoekterm") String zoekterm);
}
