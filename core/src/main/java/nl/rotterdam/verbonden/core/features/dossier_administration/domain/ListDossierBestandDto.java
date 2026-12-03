package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;

import java.io.Serializable;
import java.time.LocalDateTime;

public record ListDossierBestandDto(
        long id,
        String bestandsnaam,
        DossierBestandType bestandType,
        DossierBijlageType bijlageType,
        BijlageOpmerking opmerking,
        long grootte,
        String toegevoegdDoor,
        LocalDateTime toegevoegdOp
) implements Serializable {
}
