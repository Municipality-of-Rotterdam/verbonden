package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

/**
 * Een betaling aan de balie kan nu niet worden vastgelegd; de melding is geschikt voor de medewerker.
 */
public class BaliebetalingNietMogelijkException extends RuntimeException {

    public BaliebetalingNietMogelijkException(String message) {
        super(message);
    }
}
