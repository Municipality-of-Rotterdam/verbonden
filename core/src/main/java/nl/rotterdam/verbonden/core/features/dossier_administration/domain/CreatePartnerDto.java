package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import nl.rotterdam.verbonden.core.domain.BuitenlandsPersoonsnummer;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;

/**
 * Partner 2 voor een bestaand dossier, met óf een BSN, óf een buitenlands persoonsnummer.
 *
 * @param persoonsgegevens        alleen voor een partner zonder BSN; anders {@code null}, want die komen uit de BRP
 * @param identiteitGecontroleerd of de medewerker de identiteit heeft gecontroleerd; zo niet, dan moet dat alsnog
 *                                voordat het dossier kan worden ingediend
 */
public record CreatePartnerDto(
        BurgerServiceNummer bsn,
        BuitenlandsPersoonsnummer buitenlandsPersoonsnummer,
        PersoonsgegevensDto persoonsgegevens,
        Telefoonnummer telefoonnummer,
        Emailadres emailadres,
        boolean identiteitGecontroleerd
) {
}
