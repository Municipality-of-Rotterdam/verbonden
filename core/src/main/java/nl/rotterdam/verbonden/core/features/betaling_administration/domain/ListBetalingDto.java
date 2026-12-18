package nl.rotterdam.verbonden.core.features.betaling_administration.domain;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetaalWijze;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStatus;
import nl.rotterdam.verbonden.core.online_betalen.BetaalSoort;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Eén betaalpoging, voor de overzichten in beheer.
 *
 * @param betalingskenmerk  het kenmerk van een online betaling, of {@code null} bij een betaling aan de balie
 * @param omschrijving      de omschrijving van de betaalmutatie, of {@code null} bij de betaling van de aanvraag
 * @param betalerBsn        de partner die online betaalde, of {@code null} bij een betaling aan de balie
 * @param vastgelegdDoor    de medewerker die een betaling aan de balie vastlegde, of {@code null} bij online
 * @param afgerondOp        wanneer de uitslag binnenkwam, of {@code null} zolang die er niet is
 * @param externeReferentie     het kenmerk bij de betaalprovider, of {@code null} als de betaling daar niet aankwam
 * @param uitslagVastgelegdDoor de medewerker die de uitslag zelf vastlegde, of {@code null} als de betaalprovider
 *                              hem meldde of hij er nog niet is
 */
public record ListBetalingDto(
        UUID dossierId,
        String betalingskenmerk,
        BetaalSoort soort,
        BetaalWijze wijze,
        String omschrijving,
        Bedrag bedrag,
        BetalingStatus status,
        BurgerServiceNummer betalerBsn,
        String vastgelegdDoor,
        LocalDateTime gestartOp,
        LocalDateTime afgerondOp,
        String externeReferentie,
        String uitslagVastgelegdDoor
) implements Serializable {

    /** Waarvoor betaald is, voor de weergave. */
    public String waarvoor() {
        return omschrijving != null ? omschrijving : "Aanvraag";
    }

    /** Wie betaalde, voor de weergave: de BSN van de partner, of aan de balie met de medewerker die het vastlegde. */
    public String betaaldDoor() {
        return wijze == BetaalWijze.BALIE ? "Aan de balie, vastgelegd door " + vastgelegdDoor : betalerBsn.getValue();
    }
}
