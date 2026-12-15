package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

public enum CeremonieSoort {

    KLEIN("Klein", 2, 8),
    MIDDELGROOT("Middelgroot", 4, 16),
    GROOT("Groot", 4, 100);

    private static final int AANTAL_PARTNERS = 2;
    private static final int MIN_AANTAL_GETUIGEN = 2;

    private final String label;
    private final int maxAantalGetuigen;
    private final int maxAantalBezoekers;

    CeremonieSoort(String label, int maxAantalGetuigen, int maxAantalBezoekers) {
        this.label = label;
        this.maxAantalGetuigen = maxAantalGetuigen;
        this.maxAantalBezoekers = maxAantalBezoekers;
    }

    public String getLabel() {
        return label;
    }

    /**
     * Het aantal getuigen dat minstens nodig is. Getuigen boven dit aantal zijn optioneel.
     */
    public int getMinAantalGetuigen() {
        return MIN_AANTAL_GETUIGEN;
    }

    /**
     * Het aantal getuigen dat de burger bij deze ceremonie mag opgeven.
     */
    public int getMaxAantalGetuigen() {
        return maxAantalGetuigen;
    }

    /**
     * Of de getuige met dit volgnummer optioneel is.
     */
    public boolean isGetuigeOptioneel(int volgnummer) {
        return volgnummer > MIN_AANTAL_GETUIGEN;
    }

    /**
     * Het minimale aantal bezoekers: beide partners en de verplichte getuigen tellen mee.
     */
    public int getMinAantalBezoekers() {
        return AANTAL_PARTNERS + MIN_AANTAL_GETUIGEN;
    }

    /**
     * Het maximale aantal bezoekers bij deze ceremonie;
     */
    public int getMaxAantalBezoekers() {
        return maxAantalBezoekers;
    }
}
