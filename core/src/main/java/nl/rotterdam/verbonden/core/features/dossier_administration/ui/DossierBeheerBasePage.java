package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.model.StringResourceModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Basis voor de beheerpagina's van één dossier ({@code /beheer/dossiers/{dossierId}/...}). Laadt het dossier;
 * bij een onbekend of ongeldig dossier-id gaat de medewerker terug naar het overzicht.
 */
abstract class DossierBeheerBasePage extends AdministrationBasePage {

    static final String DOSSIER_ID = "dossierId";
    static final String TAB = "tab";

    @SpringBean
    protected DossierAdministrationService dossierAdministrationService;

    protected final UUID dossierId;

    /** Het dossier zoals het was bij het openen van de pagina. */
    protected final DossierDetailDto dossier;

    DossierBeheerBasePage(PageParameters params) {
        super();
        dossierId = parseDossierId(params);
        try {
            dossier = dossierAdministrationService.findDetail(dossierId);
        } catch (IllegalArgumentException e) {
            throw new RestartResponseException(DossierAdministrationPage.class);
        }
    }

    /** De detailpagina van het dossier. */
    public static PageParameters parametersVoor(UUID dossierId) {
        return new PageParameters().set(DOSSIER_ID, dossierId.toString());
    }

    /** De detailpagina van het dossier, met de gegeven tab gekozen. */
    static PageParameters parametersVoor(UUID dossierId, DossierTab tab) {
        return parametersVoor(dossierId).set(TAB, tab.getParameterwaarde());
    }

    private static UUID parseDossierId(PageParameters params) {
        try {
            return UUID.fromString(params.get(DOSSIER_ID).toString(""));
        } catch (IllegalArgumentException e) {
            throw new RestartResponseException(DossierAdministrationPage.class);
        }
    }

    /**
     * Voert een wijziging uit die het dossier goedkoper kan maken. Heeft het paar daarna te veel betaald, dan krijgt de
     * medewerker dat direct na het opslaan één keer te zien, met het bedrag. Alleen als de wijziging dat bedrag
     * veranderde: was er al evenveel te veel betaald, dan staat dat al op de kostentab.
     */
    protected void wijzigMetMeldingBijTeVeelBetaald(Runnable wijziging) {
        wijzigMetMeldingBijTeVeelBetaald(() -> {
            wijziging.run();
            return null;
        });
    }

    /**
     * Als {@link #wijzigMetMeldingBijTeVeelBetaald(Runnable)}, voor een wijziging met een uitkomst.
     *
     * @return de uitkomst van de wijziging
     */
    protected <T> T wijzigMetMeldingBijTeVeelBetaald(Supplier<T> wijziging) {
        Optional<Bedrag> voor = dossierAdministrationService.findTeVeelBetaald(dossierId);
        T uitkomst = wijziging.get();
        dossierAdministrationService.findTeVeelBetaald(dossierId)
                .filter(na -> !voor.equals(Optional.of(na)))
                .ifPresent(na -> getSession().warn(new StringResourceModel("dossier.beheer.te.veel.betaald", this)
                        .setParameters(DossierDetailPage.prijs(na))
                        .getString()));
        return uitkomst;
    }

    /**
     * Terug naar de detailpagina, die het dossier opnieuw laadt, op de tab waar de wijziging te zien is.
     */
    protected void naarDetailPagina(DossierTab tab) {
        setResponsePage(DossierDetailPage.class, parametersVoor(dossierId, tab));
    }
}
