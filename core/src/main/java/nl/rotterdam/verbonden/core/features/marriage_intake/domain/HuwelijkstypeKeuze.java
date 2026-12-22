package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import nl.rotterdam.verbonden.core.domain.Bedrag;

/**
 * Een huwelijkstype zoals de intake het uit de database haalt, met de vaste locatie als het type daaraan gekoppeld is.
 */
public record HuwelijkstypeKeuze(
        long id,
        CeremonieSoort soort,
        String titel,
        Bedrag prijs,
        String tekst,
        boolean active,
        Long locatieId,
        String locatieNaam
) {
}
