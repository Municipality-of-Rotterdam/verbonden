package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.identity.AuthenticatedUser;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.WorkflowRechten;

import java.util.List;

final class WorkflowActies {
    private WorkflowActies() {
    }

    static boolean magToewijzen(AuthenticatedUser gebruiker) {
        return WorkflowRechten.magToewijzen(gebruiker);
    }

    static boolean magStatusWijzigen(AuthenticatedUser gebruiker, String behandelaar) {
        return WorkflowRechten.magStatusWijzigen(gebruiker, behandelaar);
    }

    static boolean magToegewezenWorden(DossierStatus status) {
        return status.kanToewijzen();
    }

    static List<DossierStatus> vervolgstatussen(DossierStatus status) {
        List<DossierStatus> kandidaten = List.of(DossierStatus.IN_BEHANDELING, DossierStatus.WACHT_OP_AANVULLING,
                DossierStatus.WACHT_OP_BETALING, DossierStatus.WACHT_OP_CEREMONIE,
                DossierStatus.AKTE_PASSEREN, DossierStatus.AKTE_GEPASSEERD, DossierStatus.GEANNULEERD);
        return kandidaten.stream().filter(status.volgendeStatussen()::contains).toList();
    }
}
