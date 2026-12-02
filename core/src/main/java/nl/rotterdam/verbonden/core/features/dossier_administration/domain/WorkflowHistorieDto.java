package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import java.time.LocalDateTime;
import java.io.Serializable;

public record WorkflowHistorieDto(WorkflowStatus status, String medewerker, LocalDateTime gewijzigdOp,
                                  String behandelaar) implements Serializable {
}
