package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import nl.rotterdam.verbonden.core.domain.Telefoonnummer;

/**
 * De gegevens van de locatie die het paar zelf kiest. Naam, adres en telefoonnummer zijn verplicht; witruimte rond
 * de tekst wordt weggehaald en een lege contactpersoon wordt {@code null}.
 */
public record SaveVrijeTrouwlocatieDto(
        String naam,
        String adres,
        Telefoonnummer telefoonnummer,
        String contactpersoon
) {

    public SaveVrijeTrouwlocatieDto {
        if (isLeeg(naam) || isLeeg(adres) || telefoonnummer == null) {
            throw new IllegalArgumentException("Naam, adres en telefoonnummer van de vrije trouwlocatie zijn verplicht");
        }
        naam = naam.trim();
        adres = adres.trim();
        contactpersoon = isLeeg(contactpersoon) ? null : contactpersoon.trim();
    }

    private static boolean isLeeg(String waarde) {
        return waarde == null || waarde.isBlank();
    }
}
