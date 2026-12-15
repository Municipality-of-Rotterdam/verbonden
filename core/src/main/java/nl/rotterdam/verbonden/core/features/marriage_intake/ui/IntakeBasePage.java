package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.burger_common.BurgerBasePage;
import nl.rotterdam.verbonden.core.burger_common.MijnLoketBreadcrumbPanel;
import nl.rotterdam.verbonden.core.burger_common.MijnLoketBreadcrumbPanel.Kruimel;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierAccessOutcome;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.GetuigeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlert;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlertType;
import nl.rotterdam.nl_design_system.wicket.components.heading.RdHeading;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.head.JavaScriptHeaderItem;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.AbstractLink;
import org.apache.wicket.markup.html.link.Link;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.spring.injection.annot.SpringBean;

import java.util.List;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.extractDossierId;
import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;

public abstract class IntakeBasePage extends BurgerBasePage {

    @SpringBean
    private MarriageIntakeService marriageIntakeService;

    protected UUID dossierId;

    private boolean showWrongDossierWarning;
    private boolean showInvitationBlockedWarning;
    private boolean showNotAuthorizedWarning;

    protected IntakeSidebarPanel keuzesSidebar;

    protected abstract IModel<DossierSamenvattingDto> getSidebarDossierModel();

    protected IModel<List<PartnerGegevensDto>> getSidebarPartnerGegevensModel() {
        return LoadableDetachableModel.of(() ->
                dossierId == null ? List.of() : marriageIntakeService.findPartnerGegevens(dossierId));
    }

    protected IModel<List<GetuigeDto>> getSidebarGetuigenModel() {
        return LoadableDetachableModel.of(() ->
                dossierId == null ? List.of() : marriageIntakeService.findGetuigen(dossierId));
    }

    protected abstract IntakeStep getActiveStep();

    protected boolean hasStepNavigation() {
        return true;
    }

    protected boolean toonVolgendeStap() {
        return true;
    }

    protected boolean hasIntakeStepLayout() {
        return hasStepNavigation();
    }

    protected boolean hasIntakeContentBorder() {
        return true;
    }

    protected IModel<String> getStepHeadingModel() {
        return Model.of("");
    }

    protected IModel<String> getStepQuestionModel() {
        return null;
    }

    protected IModel<String> getStepIntroModel() {
        return Model.of("");
    }

    /**
     * Returns {@code true} when the page requires a valid (non-null) dossier ID to render.
     * Override to return {@code false} on pages that can render without an existing dossier
     * (e.g. the intake form where a new dossier can be created).
     */
    protected boolean requiresDossier() {
        return true;
    }

    /**
     * Returns {@code true} when the page may be shown for a dossier that has already been submitted.
     * All other intake pages change the dossier, so they redirect to the {@link AanvraagStatusPage}
     * once the dossier is no longer a {@link DossierStatus#CONCEPT}.
     */
    protected boolean isToegestaanNaIndienen() {
        return false;
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();

        UUID requestedDossierId = extractDossierId(getPageParameters());
        if (requestedDossierId != null) {
            DossierAccessOutcome outcome = marriageIntakeService.resolveAccess(requestedDossierId, getCurrentBsn());
            switch (outcome.scenario()) {
                case GRANTED -> dossierId = outcome.dossierId();
                case SWITCHED_DOSSIER -> {
                    dossierId = outcome.dossierId();
                    showWrongDossierWarning = true;
                }
                case INVITATION_BLOCKED -> {
                    dossierId = outcome.dossierId();
                    showInvitationBlockedWarning = true;
                }
                case INVITED -> throw new RestartResponseException(
                        DossierUitnodigingPage.class, makeDossierPageParameters(requestedDossierId));
                case NOT_AUTHORIZED -> showNotAuthorizedWarning = true;
            }
        } else {
            marriageIntakeService.findDossierIdByBsn(getCurrentBsn()).ifPresent(id -> dossierId = id);
        }

        if (dossierId == null && showNotAuthorizedWarning && requiresDossier()) {
            throw new RestartResponseException(MarriageIntakePage.class, makeDossierPageParameters(extractDossierId(getPageParameters())));
        }

        boolean ingediend = dossierId != null && marriageIntakeService.findStatus(dossierId) != DossierStatus.CONCEPT;
        if (ingediend && !isToegestaanNaIndienen()) {
            throw new RestartResponseException(AanvraagStatusPage.class, makeDossierPageParameters(dossierId));
        }

        pageBody.add(new MijnLoketBreadcrumbPanel("breadcrumb", List.of(
                new Kruimel(getString("intake.breadcrumb.mijndag"), MarriageIntakePage.class,
                        dossierId != null ? makeDossierPageParameters(dossierId) : new PageParameters()))));

        RdAlert wrongDossierAlert = new RdAlert("wrongDossierAlert",
                new ResourceModel("intake.alert.wrong.dossier"), RdAlertType.WARNING);
        wrongDossierAlert.setVisible(showWrongDossierWarning);
        pageBody.add(wrongDossierAlert);

        RdAlert invitationBlockedAlert = new RdAlert("invitationBlockedAlert",
                new ResourceModel("intake.alert.invitation.blocked"), RdAlertType.WARNING);
        invitationBlockedAlert.setVisible(showInvitationBlockedWarning);
        pageBody.add(invitationBlockedAlert);

        RdAlert notAuthorizedAlert = new RdAlert("notAuthorizedAlert",
                new ResourceModel("intake.alert.not.authorized"), RdAlertType.WARNING);
        notAuthorizedAlert.setVisible(showNotAuthorizedWarning);
        pageBody.add(notAuthorizedAlert);

        boolean intakeStepLayout = hasIntakeStepLayout();
        if (intakeStepLayout) {
            pageBody.add(AttributeModifier.append("class", "rd-intake-step-layout"));
        }
        if (intakeStepLayout && !hasStepNavigation()) {
            pageBody.add(AttributeModifier.append("class", "rd-intake-step-layout--first-step"));
        }
        if (!hasIntakeContentBorder()) {
            pageBody.add(AttributeModifier.append("class", "rd-intake-content--unbordered"));
        }
        WebMarkupContainer intakeHeader = new WebMarkupContainer("intakeHeader");
        intakeHeader.setVisible(intakeStepLayout);
        intakeHeader.add(new RdHeading("intakeHeading", new ResourceModel("intake.heading"), 1));

        WebMarkupContainer stepDetails = new WebMarkupContainer("stepDetails");
        stepDetails.setVisible(intakeStepLayout);
        IModel<String> stepQuestionModel = getStepQuestionModel();
        Label stepQuestion = new Label("stepQuestion",
                stepQuestionModel != null ? stepQuestionModel : Model.of(""));
        stepQuestion.setVisible(stepQuestionModel != null);
        stepDetails.add(new Label("stepHeading", getStepHeadingModel()),
                stepQuestion,
                new Label("stepIntro", getStepIntroModel()).setEscapeModelStrings(false));

        pageBody.add(
                intakeHeader,
                stepDetails,
                createNavigationContainer("vorigeStapContainer", createNavigationLink("vorigeStap", vorigeStap()),
                        vorigeStap(), "intake.button.vorige", false),
                createNavigationContainer("volgendeStapContainer", newVolgendeStapLink("volgendeStap", volgendeStap()),
                        volgendeStap(), "intake.button.volgende", true)
        );

        keuzesSidebar = new IntakeSidebarPanel("keuzesSidebar", getSidebarDossierModel(),
                getSidebarPartnerGegevensModel(), getSidebarGetuigenModel(), getActiveStep());
        pageBody.add(keuzesSidebar);
    }

    private WebMarkupContainer createNavigationContainer(String id, AbstractLink link, IntakeStep targetStep,
                                                         String labelKey, boolean volgendeStap) {
        WebMarkupContainer container = new WebMarkupContainer(id) {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(hasIntakeStepLayout() && hasStepNavigation() && targetStep != null
                        && (!volgendeStap || toonVolgendeStap()));
            }
        };
        link.add(new Label("label", new ResourceModel(labelKey)));
        container.add(link);
        return container;
    }

    /**
     * Maakt de link 'Volgende stap'. Override dit op een pagina met verplichte velden, zodat de link
     * het formulier eerst valideert (bijv. met een {@link org.apache.wicket.markup.html.form.SubmitLink})
     * en pas daarna {@link #gaNaarStap(IntakeStep)} aanroept.
     */
    protected AbstractLink newVolgendeStapLink(String id, IntakeStep targetStep) {
        return createNavigationLink(id, targetStep);
    }

    protected void gaNaarStap(IntakeStep targetStep) {
        if (dossierId != null && targetStep != null) {
            setResponsePage(targetStep.pageClass(), makeDossierPageParameters(dossierId));
        }
    }

    private Link<Void> createNavigationLink(String id, IntakeStep targetStep) {
        return new Link<>(id) {
            @Override
            public void onClick() {
                gaNaarStap(targetStep);
            }

            @Override
            protected void onConfigure() {
                super.onConfigure();
                setEnabled(dossierId != null && targetStep != null);
            }
        };
    }

    private IntakeStep vorigeStap() {
        IntakeStep current = getActiveStep();
        if (current == null || current.ordinal() == 0) {
            return null;
        }
        return IntakeStep.values()[current.ordinal() - 1];
    }

    private IntakeStep volgendeStap() {
        IntakeStep current = getActiveStep();
        if (current == null || current.ordinal() == IntakeStep.values().length - 1) {
            return null;
        }
        return IntakeStep.values()[current.ordinal() + 1];
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(MarriageIntakeHeaderItems.MARRIAGE_INTAKE_CSS);
        response.render(JavaScriptHeaderItem.forReference(
                new PackageResourceReference(IntakeBasePage.class, "intake-read-aloud.js")));
    }
}
