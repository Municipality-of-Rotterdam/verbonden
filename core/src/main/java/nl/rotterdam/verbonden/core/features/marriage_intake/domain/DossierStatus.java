package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Status van een dossier, vanaf concept tot en met de afhandeling. Een burger kan alleen een concept wijzigen
 * en heeft hoogstens één actief dossier. Een geannuleerd dossier blijft bewaard, maar telt niet meer mee.
 */
public enum DossierStatus {
    CONCEPT("Concept"),
    INGEDIEND("Ingediend"),
    TOEGEWEZEN("Toegewezen"),
    IN_BEHANDELING("In behandeling"),
    WACHT_OP_AANVULLING("Wacht op aanvulling"),
    WACHT_OP_BETALING("Wacht op betaling"),
    WACHT_OP_CEREMONIE("Wacht op ceremonie"),
    AKTE_PASSEREN("Akte passeren"),
    AKTE_GEPASSEERD("Akte gepasseerd"),
    GEANNULEERD("Geannuleerd");

    public static final Set<DossierStatus> ACTIEF = Set.copyOf(EnumSet.complementOf(EnumSet.of(GEANNULEERD)));
    /** Na het indienen kan een medewerker een betaalmutatie toevoegen en kan de burger die betalen. */
    public static final Set<DossierStatus> BETAALMUTATIES_MOGELIJK =
            Set.copyOf(EnumSet.complementOf(EnumSet.of(CONCEPT, GEANNULEERD)));

    private final String label;

    DossierStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isActief() {
        return ACTIEF.contains(this);
    }

    public boolean kanToewijzen() {
        return EnumSet.of(INGEDIEND, IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_BETALING,
                WACHT_OP_CEREMONIE).contains(this);
    }

    public boolean kanOvergaanNaar(DossierStatus doel) {
        if (doel == null || doel == this || doel == CONCEPT || doel == INGEDIEND) {
            return this == CONCEPT && doel == INGEDIEND;
        }
        return switch (this) {
            case CONCEPT -> doel == GEANNULEERD;
            case INGEDIEND -> doel == TOEGEWEZEN || doel == GEANNULEERD;
            case TOEGEWEZEN, AKTE_GEPASSEERD -> true;
            case IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_BETALING ->
                    doel != AKTE_PASSEREN && doel != AKTE_GEPASSEERD;
            case WACHT_OP_CEREMONIE -> doel != AKTE_GEPASSEERD;
            case AKTE_PASSEREN -> doel == AKTE_GEPASSEERD;
            case GEANNULEERD -> false;
        };
    }
}
