package nl.rotterdam.verbonden.core.features.location_administration.ui;

import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldSelect;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ChangeBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeInstantiation;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.form.EnumChoiceRenderer;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;

@AuthorizeInstantiation({Roles.BEHEER, Roles.SUPERUSER})
public class BeschikbaarheidUpdatePage extends AdministrationBasePage {

    @SpringBean
    private LocationAdministrationService locationAdministrationService;

    public BeschikbaarheidUpdatePage(PageParameters params) {
        Long locatieId = params.get("locatieId").toOptionalLong();
        Long id = params.get("id").toOptionalLong();

        if (locatieId == null || id == null) {
            setResponsePage(LocationAdministrationPage.class);
            return;
        }

        ChangeBeschikbaarheidDto dto = locationAdministrationService.findBeschikbaarheidById(id).orElse(null);
        if (dto == null) {
            PageParameters terugParams = new PageParameters();
            terugParams.add("id", locatieId);
            setResponsePage(LocationUpdatePage.class, terugParams);
            return;
        }

        PageParameters terugParams = new PageParameters();
        terugParams.add("id", locatieId);

        FeedbackPanel feedback = new FeedbackPanel("feedback");
        feedback.setOutputMarkupId(true);
        pageBody.add(
                new BookmarkablePageLink<>("terugLink", LocationUpdatePage.class, terugParams),
                feedback,
                new ChangeBeschikbaarheidForm("beschikbaarheidForm", dto, locatieId)
        );
    }

    private class ChangeBeschikbaarheidForm extends Form<BeschikbaarheidFormDto> {

        private final long beschikbaarheidId;
        private final long locatieId;

        ChangeBeschikbaarheidForm(String id, ChangeBeschikbaarheidDto dto, long locatieId) {
            super(id, Model.of(BeschikbaarheidFormDto.vanDto(dto)));
            this.beschikbaarheidId = dto.id();
            this.locatieId = locatieId;
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            IModel<BeschikbaarheidFormDto> model = getModel();
            add(
                    new RdFormFieldSelect<>("ceremonieSoort",
                            LambdaModel.of(model, BeschikbaarheidFormDto::getCeremonieSoort,
                                    BeschikbaarheidFormDto::setCeremonieSoort),
                            Model.of("Ceremonie"),
                            Arrays.asList(CeremonieSoort.values()),
                            new LambdaChoiceRenderer<>(CeremonieSoort::getLabel, CeremonieSoort::name))
                            .setRequired(true),
                    new RdFormFieldSelect<>("dagVanDeWeek",
                            LambdaModel.of(model, BeschikbaarheidFormDto::getDagVanDeWeek,
                                    BeschikbaarheidFormDto::setDagVanDeWeek),
                            Model.of("Dag van de week"),
                            Arrays.asList(DayOfWeek.values()),
                            new DayOfWeekChoiceRenderer())
                            .setRequired(true),
                    new RdFormFieldTextInput<>("startTijd",
                            LambdaModel.of(model, BeschikbaarheidFormDto::getStartTijd,
                                    BeschikbaarheidFormDto::setStartTijd),
                            Model.of("Starttijd")).setRequired(true).setHtmlInputType("time").setModelType(LocalTime.class),
                    new RdFormFieldTextInput<>("eindTijd",
                            LambdaModel.of(model, BeschikbaarheidFormDto::getEindTijd,
                                    BeschikbaarheidFormDto::setEindTijd),
                            Model.of("Eindtijd")).setRequired(true).setHtmlInputType("time").setModelType(LocalTime.class),
                    new RdFormFieldTextInput<>("duurInMinuten",
                            LambdaModel.of(model, BeschikbaarheidFormDto::getDuurInMinuten,
                                    BeschikbaarheidFormDto::setDuurInMinuten),
                            Model.of("Duur (minuten)")).setRequired(true)
                            .setHtmlInputType("number")
                            .setModelType(Integer.class),

                    new RdFormFieldTextInput<>("prijs",
                            LambdaModel.of(model, BeschikbaarheidFormDto::getPrijs,
                                    BeschikbaarheidFormDto::setPrijs),
                            Model.of("Prijs (euro)")).setRequired(true).setHtmlInputType("number")
                            .setModelType(Bedrag.class)
                            .withTextInput((input, veld) -> input.add(AttributeModifier.replace("step", "0.01"))),
                    new RdFormFieldTextInput<>("ingangsdatum",
                            LambdaModel.of(model, BeschikbaarheidFormDto::getIngangsdatum,
                                    BeschikbaarheidFormDto::setIngangsdatum),
                            Model.of("Ingangsdatum")).setRequired(true)
                            .setHtmlInputType("date")
                            .setModelType(LocalDate.class),
                    new RdFormFieldTextInput<>("einddatum",
                            LambdaModel.of(model, BeschikbaarheidFormDto::getEinddatum,
                                    BeschikbaarheidFormDto::setEinddatum),
                            Model.of("Einddatum")).setRequired(true).setHtmlInputType("date")
                            .setModelType(LocalDate.class),
                    new RdButton("opslaan", Model.of("Opslaan"))
            );
        }

        @Override
        protected void onSubmit() {
            BeschikbaarheidFormDto f = getModelObject();
            locationAdministrationService.updateBeschikbaarheid(new ChangeBeschikbaarheidDto(
                    beschikbaarheidId,
                    f.getCeremonieSoort(),
                    f.getDagVanDeWeek(),
                    f.getStartTijd(),
                    f.getEindTijd(),
                    f.getDuurInMinuten(),
                    f.getPrijs() != null ? f.getPrijs() : Bedrag.ZERO,
                    f.getIngangsdatum(),
                    f.getEinddatum()
            ));
            PageParameters params = new PageParameters();
            params.add("id", locatieId);
            setResponsePage(LocationUpdatePage.class, params);
        }
    }
}
