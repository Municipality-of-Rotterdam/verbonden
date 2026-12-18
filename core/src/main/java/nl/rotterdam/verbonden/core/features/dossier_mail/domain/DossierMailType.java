package nl.rotterdam.verbonden.core.features.dossier_mail.domain;

/**
 * Soort e-mail.
 */
public enum DossierMailType {

    BEVESTIGING_INDIENING("Bevestiging indienen aanvraag"),
    HANDMATIG("Handmatig verstuurd");

    private final String label;

    DossierMailType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
