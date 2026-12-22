package nl.rotterdam.verbonden.core.features.marriage_intake.repository;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.GetuigeDto;
import nl.rotterdam.verbonden.core.persistence.GetuigeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GetuigenRepository extends JpaRepository<GetuigeEntity, Long> {

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.marriage_intake.domain.GetuigeDto(g.volgnummer, g.naam)
            FROM GetuigeEntity g
            WHERE g.dossier.id = :dossierId
            ORDER BY g.volgnummer
            """)
    List<GetuigeDto> findGetuigen(@Param("dossierId") long dossierId);

    Optional<GetuigeEntity> findByDossier_IdAndVolgnummer(long dossierId, int volgnummer);

    @Modifying
    @Query("delete from GetuigeEntity g where g.dossier.id = :dossierId")
    void deleteByDossier_Id(long dossierId);

    long countByDossier_IdAndNaamIsNotNull(long dossierId);
}
