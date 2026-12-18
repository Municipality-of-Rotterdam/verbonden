package nl.rotterdam.verbonden.core.features.betaling_administration.domain;

/**
 * De betaling wacht niet (meer) op de uitslag, bijvoorbeeld omdat de betaalprovider die intussen heeft gemeld.
 */
public class BetalingWachtNietOpUitslagException extends RuntimeException {

    public BetalingWachtNietOpUitslagException(String message) {
        super(message);
    }
}
