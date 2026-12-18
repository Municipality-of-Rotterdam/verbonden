package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Kerngegevens van een dossier, zonder persoonsgegevens: voor systemen die de lijst van dossiers ophalen.
 */
public record DossierOverzichtDto(
        UUID dossierId,
        String dossiernummer,
        LocalDateTime aangemaaktOp,
        LocalDateTime ingediendOp,
        DossierStatus status
) implements Serializable {
}
