package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import java.time.LocalDateTime;
import java.io.Serializable;

public record WorkflowHistorieDto(DossierStatus status, String medewerker, LocalDateTime gewijzigdOp,
                                  String behandelaar) implements Serializable {
}
