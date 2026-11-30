package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import java.util.List;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.BabsKeuzeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.*;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.DropDownChoice;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.head.OnDomReadyHeaderItem;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.springframework.dao.OptimisticLockingFailureException;

public class BabsKiezenPage extends IntakeBasePage {
    @SpringBean private MarriageIntakeService intakeService;
    @SpringBean private BabsKeuzeService babsService;

    @Override protected IntakeStep getActiveStep() { return IntakeStep.DE_DAG; }
    @Override protected IModel<String> getTitleModel() { return new ResourceModel("babs.kiezen.titel"); }
    @Override protected IModel<String> getStepHeadingModel() { return new ResourceModel("babs.kiezen.titel"); }
    @Override protected IModel<DossierSamenvattingDto> getSidebarDossierModel() {
        return LoadableDetachableModel.of(() -> intakeService.findByDossierId(dossierId));
    }

    @Override protected void onInitialize() {
        super.onInitialize();
        if (dossierId == null || intakeService.findByDossierId(dossierId).ceremonieSoort() != CeremonieSoort.GROOT) {
            throw new RestartResponseException(DeDagPage.class, DossierPageParameterUtil.makeDossierPageParameters(dossierId));
        }
        pageBody.add(new FeedbackPanel("feedback"), new ChangeBabsForm());
    }

    private class ChangeBabsForm extends Form<BabsFormDto> {
        ChangeBabsForm() { super("babsForm", Model.of(BabsFormDto.vanDto(babsService.vindVoorkeuren(dossierId)))); }

        @Override protected void onInitialize() {
            super.onInitialize();
            IModel<BabsFormDto> m = getModel();
            List<BabsKeuzeDto> choices = babsService.vindAlleBabsen();
            var renderer = new LambdaChoiceRenderer<BabsKeuzeDto>(b -> b.naam().getValue(), b -> Long.toString(b.id()));
            add(
                new DropDownChoice<>("eigen", LambdaModel.of(m, BabsFormDto::getEigen, BabsFormDto::setEigen),
                        List.of(true, false), new LambdaChoiceRenderer<>(b -> getString(b ? "babs.kiezen.ja" : "babs.kiezen.nee"), b -> b.toString())).setRequired(true),
                new DropDownChoice<>("eerste", LambdaModel.of(m, BabsFormDto::getEerste, BabsFormDto::setEerste), choices, renderer).setNullValid(true),
                new DropDownChoice<>("tweede", LambdaModel.of(m, BabsFormDto::getTweede, BabsFormDto::setTweede), choices, renderer).setNullValid(true),
                new DropDownChoice<>("derde", LambdaModel.of(m, BabsFormDto::getDerde, BabsFormDto::setDerde), choices, renderer).setNullValid(true),
                new ListView<>("babsen", choices) {
                    @Override protected void populateItem(ListItem<BabsKeuzeDto> item) {
                        BabsKeuzeDto b = item.getModelObject();
                        String foto = veiligeFoto(b.fotoUrl());
                        item.add(new Label("naam", b.naam().getValue()),
                                new org.apache.wicket.markup.html.WebMarkupContainer("foto")
                                        .add(AttributeModifier.replace("src", foto))
                                        .setVisible(foto != null));
                    }
                });
        }

        @Override protected void onSubmit() {
            try {
                babsService.wijzigAlsBurger(dossierId, getCurrentBsn(), getModelObject().naarDto());
                DeDagPage.respond(dossierId);
            } catch (IllegalArgumentException e) {
                error(getString("babs.kiezen.fout"));
            } catch (DossierNietWijzigbaarException e) {
                setResponsePage(AanvraagStatusPage.class, DossierPageParameterUtil.makeDossierPageParameters(dossierId));
            } catch (OptimisticLockingFailureException e) {
                error(getString("babs.kiezen.gewijzigd"));
            }

        }
    }

    private static String veiligeFoto(String url) {
        return url != null && url.startsWith("/") && !url.startsWith("//") && !url.contains("\\")
                && url.chars().noneMatch(Character::isISOControl) ? url : null;
    }

    @Override public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(OnDomReadyHeaderItem.forScript("""
                const eigen = document.getElementById('eigen');
                const voorkeuren = document.getElementById('voorkeuren');
                const update = () => { voorkeuren.hidden = eigen.value !== 'false'; };
                eigen.addEventListener('change', update);
                update();
                """));
    }
}
