package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

/**
 * De aanvraag kost intussen iets anders dan het paar op het scherm zag, bijvoorbeeld doordat een medewerker maatwerk
 * toevoegde. Laat het paar het nieuwe bedrag eerst zien.
 */
public class BedragGewijzigdException extends RuntimeException {

    public BedragGewijzigdException(String message) {
        super(message);
    }
}
