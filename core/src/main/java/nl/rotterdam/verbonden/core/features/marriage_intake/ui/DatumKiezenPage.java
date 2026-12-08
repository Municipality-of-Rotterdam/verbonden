package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.burger_common.BurgerBasePage;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierAccessOutcome;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.burger_common.MijnLoketBreadcrumbPanel;
import nl.rotterdam.verbonden.core.burger_common.MijnLoketBreadcrumbPanel.Kruimel;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

import java.util.List;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.extractDossierId;
import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;
import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.MarriageIntakeHeaderItems.MARRIAGE_INTAKE_CSS;

public class DatumKiezenPage extends BurgerBasePage {

    @SpringBean
    private MarriageIntakeService marriageIntakeService;

    private final UUID dossierId;

    @Override
    protected IModel<String> getTitleModel() {
        return new ResourceModel("datum.kiezen.page.title");
    }

    public DatumKiezenPage(PageParameters params) {
        UUID requestedDossierId = extractDossierId(params);
        if (requestedDossierId == null) {
            // No dossier in the URL: the intake start page finds the citizen's own dossier, if any
            throw new RestartResponseException(MarriageIntakePage.class);
        }
        this.dossierId = requestedDossierId;
    }

    public static void  respond(UUID dossierId) {
            RequestCycle.get().setResponsePage(DatumKiezenPage.class, makeDossierPageParameters(dossierId));
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();

        // Only the partners of this dossier may choose a date. In all other cases DeDagPage (via
        // IntakeBasePage) determines where the citizen belongs: own dossier, invitation or a new dossier.
        if (marriageIntakeService.resolveAccess(dossierId, getCurrentBsn()).scenario() != DossierAccessOutcome.Scenario.GRANTED) {
            throw new RestartResponseException(DeDagPage.class, makeDossierPageParameters(dossierId));
        }

        if (marriageIntakeService.findStatus(dossierId) != DossierStatus.CONCEPT) {
            throw new RestartResponseException(AanvraagStatusPage.class, makeDossierPageParameters(dossierId));
        }

        pageBody.add(new MijnLoketBreadcrumbPanel("breadcrumb", List.of(
                new Kruimel(getString("intake.breadcrumb.mijndag"), MarriageIntakePage.class, makeDossierPageParameters(dossierId)),
                new Kruimel(getString("intake.tab.dedag"), DeDagPage.class, makeDossierPageParameters(dossierId)),
                new Kruimel(getString("datum.kiezen.breadcrumb"), DatumKiezenPage.class, makeDossierPageParameters(dossierId)))));

        pageBody.add(new BookmarkablePageLink<>("terugLink", DeDagPage.class,  makeDossierPageParameters(dossierId)));

        pageBody.add(new Label("heading", new ResourceModel("datum.kiezen.heading")));

        pageBody.add(new DatumKiezenPanel("datumKiezenPanel", dossierId, false));
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(MARRIAGE_INTAKE_CSS);
    }
}
