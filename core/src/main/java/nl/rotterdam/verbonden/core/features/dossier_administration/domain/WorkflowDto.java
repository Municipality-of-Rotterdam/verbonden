package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import java.util.List;
import java.io.Serializable;

public record WorkflowDto(WorkflowStatus status, String behandelaar, List<WorkflowHistorieDto> historie)
        implements Serializable {
    public WorkflowDto {
        historie = List.copyOf(historie);
    }
}
