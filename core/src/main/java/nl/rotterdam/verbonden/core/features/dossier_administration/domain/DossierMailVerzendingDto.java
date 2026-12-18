package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.features.dossier_mail.domain.DossierMailStatus;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/** Hoe ver het verzenden van een e-mail is, zonder de inhoud. */
public record DossierMailVerzendingDto(
        DossierMailStatus status,
        LocalDateTime volgendePogingOp,
        List<DossierMailPogingDto> pogingen
) implements Serializable {
}
