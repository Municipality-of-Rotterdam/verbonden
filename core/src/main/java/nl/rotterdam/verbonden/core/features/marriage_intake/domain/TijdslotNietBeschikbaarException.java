package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

/**
 * Gegooid wanneer een tijdslot niet (meer) te boeken is, of wanneer het geboekte tijdslot van een dossier bij het
 * indienen niet meer kan.
 */
public class TijdslotNietBeschikbaarException extends IllegalStateException {

    public TijdslotNietBeschikbaarException(String message) {
        super(message);
    }
}
