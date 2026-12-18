package nl.rotterdam.verbonden.core.features.betaling_administration.repository;

import nl.rotterdam.verbonden.core.features.betaling_administration.domain.ListBetalingDto;
import nl.rotterdam.verbonden.core.persistence.BetalingEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BetalingAdministrationRepository extends JpaRepository<BetalingEntity, Long> {

    String SELECT_LIST_DTO = """
            select new nl.rotterdam.verbonden.core.features.betaling_administration.domain.ListBetalingDto(
                d.uuid, b.betalingskenmerk, b.soort, b.wijze, m.omschrijving, b.bedrag, b.status, b.betalerBsn, b.vastgelegdDoor,
                b.gestartOp, b.afgerondOp, b.externeReferentie, b.uitslagVastgelegdDoor)
            from BetalingEntity b join b.dossier d left join b.betaalmutatie m
            """;

    String ZOEKTERM = """
            where :zoekterm = ''
               or b.betalingskenmerk like concat('%', :zoekterm, '%')
               or b.externeReferentie = :zoekterm
               or lower(cast(d.uuid as string)) like lower(concat('%', :zoekterm, '%'))
            """;

    /**
     * Zoekt op (een deel van) het betalingskenmerk of het dossier-ID, of op het kenmerk bij de betaalprovider (bij
     * OBM het basket-id); een lege zoekterm geeft alles. Nieuwste eerst.
     */
    @Query(value = SELECT_LIST_DTO + ZOEKTERM + " order by b.id desc",
            countQuery = "select count(b) from BetalingEntity b join b.dossier d " + ZOEKTERM)
    Page<ListBetalingDto> search(@Param("zoekterm") String zoekterm, Pageable pageable);

    @Query("select count(b) from BetalingEntity b join b.dossier d " + ZOEKTERM)
    long count(@Param("zoekterm") String zoekterm);

    @Query(SELECT_LIST_DTO + " where d.uuid = :dossierId order by b.id")
    List<ListBetalingDto> findByDossierId(@Param("dossierId") UUID dossierId);

    /** De kenmerken van de betalingen met deze status, gestart op of voor {@code gestartVoor}, oudste eerst. */
    @Query("select b.betalingskenmerk from BetalingEntity b where b.status = :status and b.gestartOp <= :gestartVoor "
            + "order by b.gestartOp, b.id")
    List<String> findKenmerkenVanWachtendeBetalingen(@Param("status") BetalingStatus status,
                                                    @Param("gestartVoor") LocalDateTime gestartVoor);

    Optional<BetalingEntity> findByBetalingskenmerk(String betalingskenmerk);

    boolean existsByBetalingskenmerkAndDossier_Uuid(String betalingskenmerk, UUID dossierUuid);

    /** Vergrendelt de betaling ({@code select ... for update}) tot het einde van de transactie. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<BetalingEntity> findByBetalingskenmerkAndDossier_Uuid(String betalingskenmerk, UUID dossierUuid);
}
