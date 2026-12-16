package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

/**
 * Een betaling aan de balie, met het betaalbewijs.
 *
 * @param bestandsnaam de naam van het betaalbewijs zoals de browser die meestuurde
 * @param betaalbewijs de inhoud van het betaalbewijs: een pdf of afbeelding
 */
public record CreateBaliebetalingDto(
        String bestandsnaam,
        byte[] betaalbewijs
) {
}
