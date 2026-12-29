package nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;

import java.util.UUID;

/**
 * Resultaat van de partner-query van de trouwlijst: alleen de velden die de lijst nodig heeft.
 *
 * @param bsn     {@code null} voor een partner zonder BSN
 * @param brpNaam de vastgelegde naam uit de BRP, of {@code null} wanneer die ontbreekt
 */
public record TrouwlijstPartnerGegevensDto(
        UUID dossierId,
        BurgerServiceNummer bsn,
        String brpNaam,
        String voornamen,
        String achternaam,
        Emailadres emailadres,
        Telefoonnummer telefoonnummer
) {
}
