package nl.rotterdam.verbonden.remote_local.features.testdossier.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.form_field_checkbox.RdFormFieldCheckbox;
import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldSelect;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierDetailPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.remote_local.features.testdossier.CreateTestdossierDto;
import nl.rotterdam.verbonden.remote_local.features.testdossier.TestdossierNietMogelijkException;
import nl.rotterdam.verbonden.remote_local.features.testdossier.TestdossierService;
import nl.rotterdam.verbonden.remote_local.features.testdossier.TestdossierStatus;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.spring.injection.annot.SpringBean;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Maakt lokaal in één stap een testdossier, zodat een beheerscherm direct getest kan worden. Bestaat alleen in
 * {@code remote-local}.
 */
public class TestdossierPage extends AdministrationBasePage {

    @SpringBean
    private TestdossierService testdossierService;

    public TestdossierPage() {
        pageBody.add(
                new FeedbackPanel("feedback"),
                new CreateTestdossierForm("testdossierForm")
        );
    }

    private class CreateTestdossierForm extends Form<TestdossierFormDto> {

        CreateTestdossierForm(String id) {
            super(id, Model.of(new TestdossierFormDto()));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            List<IntakeMarriageTypeDto> huwelijkstypen = testdossierService.findAllHuwelijkstypen();
            getModelObject().setHuwelijkstype(huwelijkstypen.isEmpty() ? null : huwelijkstypen.getFirst());
            add(
                    new RdFormFieldSelect<>("huwelijkstype",
                            LambdaModel.of(getModel(), TestdossierFormDto::getHuwelijkstype,
                                    TestdossierFormDto::setHuwelijkstype),
                            Model.of("Ceremonie"),
                            huwelijkstypen,
                            new LambdaChoiceRenderer<>(CreateTestdossierForm::ceremonieLabel,
                                    t -> Long.toString(t.id())))
                            .setRequired(true),
                    new RdFormFieldSelect<>("status",
                            LambdaModel.of(getModel(), TestdossierFormDto::getStatus, TestdossierFormDto::setStatus),
                            Model.of("Status"),
                            Arrays.asList(TestdossierStatus.values()),
                            new LambdaChoiceRenderer<>(TestdossierStatus::getLabel, (TestdossierStatus s) -> s.name()))
                            .setRequired(true),
                    new RdFormFieldCheckbox("internationaleAkte",
                            LambdaModel.of(getModel(), TestdossierFormDto::isInternationaleAkte,
                                    TestdossierFormDto::setInternationaleAkte),
                            Model.of("Internationale akte"),
                            Model.of("Daarmee kost ook een gratis ceremonie geld")),
                    new RdButton("maken", Model.of("Testdossier maken"))
            );
        }

        private static String ceremonieLabel(IntakeMarriageTypeDto huwelijkstype) {
            return huwelijkstype.titel() + (huwelijkstype.prijs() == null || !huwelijkstype.prijs().isPositive() ? " (gratis)" : "");
        }

        @Override
        protected void onSubmit() {
            TestdossierFormDto form = getModelObject();
            try {
                UUID dossierId = testdossierService.createTestdossier(new CreateTestdossierDto(
                        form.getHuwelijkstype().id(), form.getStatus(), form.isInternationaleAkte()));
                setResponsePage(DossierDetailPage.class, DossierDetailPage.parametersVoor(dossierId));
            } catch (TestdossierNietMogelijkException e) {
                error(e.getMessage());
            }
        }
    }
}
