package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.core.request.handler.IPageRequestHandler;
import org.apache.wicket.core.request.handler.RenderPageRequestHandler;
import org.apache.wicket.request.cycle.PageRequestHandlerTracker;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

import java.util.UUID;

/**
 * Basis voor de beheerpagina's van één dossier ({@code /beheer/dossiers/{dossierId}/...}). Laadt het dossier;
 * bij een onbekend of ongeldig dossier-id gaat de medewerker terug naar het overzicht.
 *
 * <p>Het laden legt de inzage vast in het auditlog. Na verversen of de terugknop laadt de pagina het dossier
 * opnieuw, zodat ook dat in het auditlog komt (zie {@link #onBeforeRender()}).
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

    static PageParameters parametersVoor(UUID dossierId) {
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
     * Toont Wicket een bewaarde instantie van deze pagina opnieuw (F5 of de terugknop), dan zou de medewerker het
     * dossier opnieuw zien zonder dat dat in het auditlog komt. Daarom komt er dan een nieuwe instantie, die het
     * dossier opnieuw laadt. Niet na een formulier of link op de pagina zelf: dan toont de pagina bijvoorbeeld
     * een foutmelding, en is de inzage al vastgelegd.
     */
    @Override
    protected void onBeforeRender() {
        if (isBewaardeInstantieOpnieuwGetoond()) {
            throw new RestartResponseException(getPageClass(), getPageParameters());
        }
        super.onBeforeRender();
    }

    private boolean isBewaardeInstantieOpnieuwGetoond() {
        // De eerste handler van het request: bij een formulier of link is dat een ListenerRequestHandler
        IPageRequestHandler eerste = PageRequestHandlerTracker.getFirstHandler(getRequestCycle());
        return eerste instanceof RenderPageRequestHandler render
                && !render.getPageProvider().doesProvideNewPage()
                && render.getPage() == this;
    }

    /**
     * Terug naar de detailpagina, die het dossier opnieuw laadt, op de tab waar de wijziging te zien is.
     */
    protected void naarDetailPagina(DossierTab tab) {
        setResponsePage(DossierDetailPage.class, parametersVoor(dossierId, tab));
    }
}
