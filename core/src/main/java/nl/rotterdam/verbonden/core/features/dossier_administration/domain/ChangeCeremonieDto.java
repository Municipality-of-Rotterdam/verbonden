package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveVrijeTrouwlocatieDto;

public record ChangeCeremonieDto(
        RegistratieType registratieType,
        long huwelijkstypeId,
        CeremonieTaal taal,
        int aantalBezoekers,
        Long locatieId,
        SaveVrijeTrouwlocatieDto vrijeTrouwlocatie
) {
}
