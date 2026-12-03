package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;

public record CreateDossierBestandDto(
        String bestandsnaam,
        DossierBijlageType bijlageType,
        BijlageOpmerking opmerking,
        byte[] inhoud
) {
}
