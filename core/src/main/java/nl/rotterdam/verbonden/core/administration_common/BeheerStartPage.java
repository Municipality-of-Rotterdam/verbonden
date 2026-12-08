package nl.rotterdam.verbonden.core.administration_common;

import nl.rotterdam.verbonden.core.features.babs_administration.ui.BabsAdministrationPage;
import nl.rotterdam.verbonden.core.features.dossier_audit.ui.AuditAdministrationPage;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.ui.VerbondenBasePage;
import org.apache.wicket.Application;
import org.apache.wicket.Page;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeInstantiation;

/**
 * Het adres {@code /beheer}, waar een medewerker na het inloggen terechtkomt. Stuurt door naar de eerste pagina die
 * hij mag openen: het BABS-overzicht, of voor wie alleen de rol AUDIT heeft het auditlog.
 */
@AuthorizeInstantiation({Roles.BEHEER, Roles.SUPERUSER, Roles.KEYUSER, Roles.WERKVERDELER, Roles.PLANNER,
        Roles.MEDEWERKER, Roles.BABS, Roles.AUDIT})
public class BeheerStartPage extends VerbondenBasePage {

    public BeheerStartPage() {
        Class<? extends Page> start = magOpenen(BabsAdministrationPage.class)
                ? BabsAdministrationPage.class : AuditAdministrationPage.class;
        throw new RestartResponseException(start);
    }

    private static boolean magOpenen(Class<? extends Page> pagina) {
        return Application.get().getSecuritySettings().getAuthorizationStrategy().isInstantiationAuthorized(pagina);
    }
}
