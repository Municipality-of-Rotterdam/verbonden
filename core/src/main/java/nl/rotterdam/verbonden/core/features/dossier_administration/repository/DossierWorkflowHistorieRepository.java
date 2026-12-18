package nl.rotterdam.verbonden.core.features.dossier_administration.repository;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.WorkflowHistorieDto;
import nl.rotterdam.verbonden.core.persistence.DossierWorkflowHistorieEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface DossierWorkflowHistorieRepository extends JpaRepository<DossierWorkflowHistorieEntity, Long> {
    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.dossier_administration.domain.WorkflowHistorieDto(
                h.status, h.medewerker, h.gewijzigdOp, h.behandelaar)
            FROM DossierWorkflowHistorieEntity h WHERE h.dossier.uuid = :uuid ORDER BY h.id
            """)
    List<WorkflowHistorieDto> findHistorie(@Param("uuid") UUID uuid);
}
