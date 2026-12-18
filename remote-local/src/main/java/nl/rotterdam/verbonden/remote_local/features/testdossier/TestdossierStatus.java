package nl.rotterdam.verbonden.remote_local.features.testdossier;

/** Hoe ver een testdossier is ingevuld. */
public enum TestdossierStatus {

    /** Alleen de ceremonie en partner 1: datum, partner 2 en getuigen ontbreken nog. */
    CONCEPT_INCOMPLEET("Concept, nog niet compleet"),
    /** Alles ingevuld, nog niet ingediend. */
    CONCEPT_COMPLEET("Concept, compleet"),
    /** Compleet en ingediend, zonder dat er een betaling is vastgelegd. */
    INGEDIEND("Ingediend (zonder betaling)");

    private final String label;

    TestdossierStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
