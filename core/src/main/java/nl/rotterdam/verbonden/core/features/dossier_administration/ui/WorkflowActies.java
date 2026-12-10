package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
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
