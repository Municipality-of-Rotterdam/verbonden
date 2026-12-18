package nl.rotterdam.verbonden.core.administration_common;

import nl.rotterdam.verbonden.core.features.babs_administration.ui.BabsAdministrationPage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierAdministrationPage;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.ui.VerbondenBasePage;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeInstantiation;

/**
 * Startpagina van beheer ({@code /beheer}), waar een medewerker na het inloggen terechtkomt. Toont zelf niets: wie
 * dossiers mag openen gaat naar het dossieroverzicht, de rest (zoals een BABS) naar het BABS-overzicht.
 */
@AuthorizeInstantiation({Roles.BEHEER, Roles.SUPERUSER, Roles.KEYUSER, Roles.WERKVERDELER, Roles.PLANNER,
        Roles.MEDEWERKER, Roles.BABS})
public class AdministrationStartPage extends VerbondenBasePage {

    public AdministrationStartPage() {
        Class<? extends AdministrationBasePage> startpagina =
                AdministrationBasePage.magOpenen(DossierAdministrationPage.class)
                        ? DossierAdministrationPage.class
                        : BabsAdministrationPage.class;
        throw new RestartResponseException(startpagina);
    }
}
