package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Repositoryprojectie met BSN's voor het opzoeken van namen; BSN's komen niet in de lijstweergave terecht.
 */
public record DossierZoekResultaat(
        UUID dossierId,
        String dossiernummer,
        BurgerServiceNummer bsnPartner1,
        String brpNaamPartner1,
        String voornamenPartner1,
        String achternaamPartner1,
        BurgerServiceNummer bsnPartner2,
        String brpNaamPartner2,
        String voornamenPartner2,
        String achternaamPartner2,
        RegistratieType registratieType,
        CeremonieSoort ceremonieSoort,
        AanmaakKanaal kanaal,
        LocalDateTime aangemaaktOp,
        DossierStatus status,
        LocalDateTime ingediendOp,
        String behandelaar
) {
}
