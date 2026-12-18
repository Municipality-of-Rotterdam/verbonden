package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.Behandelaar;
import nl.rotterdam.verbonden.core.identity.AuthenticatedUser;
import nl.rotterdam.verbonden.core.identity.Roles;

import java.util.Set;

/**
 * Wie dossiers mag toewijzen en wie de status van een dossier mag wijzigen. De service controleert het, de pagina
 * toont er de knoppen mee.
 */
public final class WorkflowRechten {

    private static final Set<String> DOSSIER_ROLLEN = Set.of(Roles.BEHEER, Roles.SUPERUSER, Roles.KEYUSER,
            Roles.WERKVERDELER, Roles.PLANNER, Roles.MEDEWERKER);

    private WorkflowRechten() {
    }

    public static boolean magToewijzen(AuthenticatedUser gebruiker) {
        return gebruiker != null && (isBeheer(gebruiker) || gebruiker.hasRole(Roles.WERKVERDELER));
    }

    /**
     * Beheer mag het altijd. Verder alleen een medewerker met een dossierrol: bij een dossier met een behandelaar
     * alleen die behandelaar, bij een dossier zonder behandelaar iedereen, zodat bijvoorbeeld een concept van de
     * balie geannuleerd kan worden.
     */
    public static boolean magStatusWijzigen(AuthenticatedUser gebruiker, String behandelaar) {
        if (gebruiker == null) {
            return false;
        }
        if (isBeheer(gebruiker)) {
            return true;
        }
        return gebruiker.getRoles().stream().anyMatch(DOSSIER_ROLLEN::contains)
                && (behandelaar == null || Behandelaar.is(gebruiker.getUserId(), behandelaar));
    }

    private static boolean isBeheer(AuthenticatedUser gebruiker) {
        return gebruiker.hasRole(Roles.BEHEER) || gebruiker.hasRole(Roles.SUPERUSER);
    }
}
