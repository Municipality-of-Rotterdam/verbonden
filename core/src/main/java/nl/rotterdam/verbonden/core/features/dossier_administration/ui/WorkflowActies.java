package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.WorkflowStatus;
import nl.rotterdam.verbonden.core.identity.AuthenticatedUser;
import nl.rotterdam.verbonden.core.identity.Roles;

import java.util.List;
import java.util.Objects;

final class WorkflowActies {
    private WorkflowActies() {
    }

    static boolean magToewijzen(AuthenticatedUser gebruiker) {
        return gebruiker.hasRole(Roles.BEHEER) || gebruiker.hasRole(Roles.SUPERUSER)
                || gebruiker.hasRole(Roles.WERKVERDELER);
    }

    static boolean magStatusWijzigen(AuthenticatedUser gebruiker, String behandelaar) {
        return gebruiker.hasRole(Roles.BEHEER) || gebruiker.hasRole(Roles.SUPERUSER)
                || (behandelaar != null && Objects.equals(gebruiker.getUserId(), behandelaar));
    }

    static boolean magToegewezenWorden(WorkflowStatus status) {
        return status.kanToewijzen();
    }

    static List<WorkflowStatus> vervolgstatussen(WorkflowStatus status) {
        List<WorkflowStatus> kandidaten = List.of(WorkflowStatus.IN_BEHANDELING, WorkflowStatus.WACHT_OP_AANVULLING,
                WorkflowStatus.WACHT_OP_BETALING, WorkflowStatus.WACHT_OP_CEREMONIE,
                WorkflowStatus.AKTE_PASSEREN, WorkflowStatus.AKTE_GEPASSEERD, WorkflowStatus.GEANNULEERD);
        return kandidaten.stream().filter(status::kanOvergaanNaar).toList();
    }
}
