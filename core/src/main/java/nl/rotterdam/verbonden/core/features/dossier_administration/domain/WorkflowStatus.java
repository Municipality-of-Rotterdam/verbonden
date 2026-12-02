package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import java.util.EnumSet;

public enum WorkflowStatus {
    NIEUW("Nieuw"),
    TOEGEWEZEN("Toegewezen"),
    IN_BEHANDELING("In behandeling"),
    WACHT_OP_AANVULLING("Wacht op aanvulling"),
    WACHT_OP_BETALING("Wacht op betaling"),
    WACHT_OP_CEREMONIE("Wacht op ceremonie"),
    AKTE_PASSEREN("Akte passeren"),
    AKTE_GEPASSEERD("Akte gepasseerd"),
    GEANNULEERD("Geannuleerd");

    private final String label;

    WorkflowStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean kanToewijzen() {
        return EnumSet.of(NIEUW, IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_BETALING,
                WACHT_OP_CEREMONIE).contains(this);
    }

    public boolean kanOvergaanNaar(WorkflowStatus doel) {
        if (doel == null || doel == this || doel == NIEUW) {
            return false;
        }
        return switch (this) {
            case NIEUW -> doel == TOEGEWEZEN || doel == GEANNULEERD;
            case TOEGEWEZEN, AKTE_GEPASSEERD -> true;
            case IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_BETALING ->
                    doel != AKTE_PASSEREN && doel != AKTE_GEPASSEERD;
            case WACHT_OP_CEREMONIE -> doel != AKTE_GEPASSEERD;
            case AKTE_PASSEREN -> doel == AKTE_GEPASSEERD;
            case GEANNULEERD -> false;
        };
    }
}
