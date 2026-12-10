package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import java.util.List;
import java.io.Serializable;

public record WorkflowDto(DossierStatus status, String behandelaar, List<WorkflowHistorieDto> historie)
        implements Serializable {
    public WorkflowDto {
        historie = List.copyOf(historie);
    }
}
