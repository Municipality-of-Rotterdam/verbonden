package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

/**
 * Een dossier dat geld kost, kan een medewerker niet zonder betaling indienen: het paar betaalt online, of de
 * medewerker legt een betaling aan de balie vast. De melding is geschikt voor de medewerker.
 */
public class IndienenZonderBetalingNietMogelijkException extends RuntimeException {

    public IndienenZonderBetalingNietMogelijkException(String message) {
        super(message);
    }
}
