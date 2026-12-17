package nl.rotterdam.verbonden.core.features.location_administration.domain;

/**
 * Er is al een vrije locatie; er mag er hooguit één zijn (unieke index {@code uq_trouwlocaties_vrije_locatie}).
 */
public class VrijeLocatieBestaatAlException extends RuntimeException {
    public VrijeLocatieBestaatAlException() {
        super("Er is al een vrije locatie");
    }
}
