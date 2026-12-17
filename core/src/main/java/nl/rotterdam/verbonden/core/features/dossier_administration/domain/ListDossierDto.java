package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

public record ListDossierDto(
        UUID dossierId,
        String dossiernummer,
        String naamPartner1,
        String naamPartner2,
        RegistratieType registratieType,
        CeremonieSoort ceremonieSoort,
        AanmaakKanaal kanaal,
        LocalDateTime aangemaaktOp,
        DossierStatus status,
        LocalDateTime ingediendOp,
        String behandelaar
) implements Serializable {
}
