package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import java.util.UUID;
import java.io.Serializable;

public record ToewijzingDto(UUID dossierId, String behandelaar, String bevestigdeHuidigeBehandelaar)
        implements Serializable {
}
