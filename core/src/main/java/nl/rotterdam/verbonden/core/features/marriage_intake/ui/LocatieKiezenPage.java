package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButtonAppearance;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BeschikbareLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.ui.ToonValidatieBijWijziging;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.image.ExternalImage;
import org.apache.wicket.markup.html.link.ExternalLink;
import org.apache.wicket.markup.html.link.Link;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.model.StringResourceModel;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

import java.net.URI;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;

public class LocatieKiezenPage extends IntakeBasePage {

    @SpringBean
    private MarriageIntakeService marriageIntakeService;

    @Override
    protected IntakeStep getActiveStep() {
        return IntakeStep.DE_DAG;
    }

    @Override
    protected IModel<String> getTitleModel() {
        return new ResourceModel("locatie.kiezen.page.title");
    }

    @Override
    protected IModel<String> getStepHeadingModel() {
        return new ResourceModel("locatie.kiezen.heading");
    }

    @Override
    protected IModel<String> getStepIntroModel() {
        return new ResourceModel("locatie.kiezen.intro");
    }

    @Override
    protected IModel<DossierSamenvattingDto> getSidebarDossierModel() {
        return LoadableDetachableModel.of(() -> marriageIntakeService.findByDossierId(dossierId));
    }

    @Override
    protected boolean hasStepNavigation() {
        return false;
    }

    @Override
    protected boolean hasIntakeStepLayout() {
        return true;
    }

    @Override
    protected boolean hasIntakeContentBorder() {
        return false;
    }

    public static void respond(UUID dossierId) {
        RequestCycle.get().setResponsePage(LocatieKiezenPage.class, makeDossierPageParameters(dossierId));
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        if (marriageIntakeService.findByDossierId(dossierId).ceremonieSoort() != CeremonieSoort.GROOT) {
            throw new RestartResponseException(DeDagPage.class, makeDossierPageParameters(dossierId));
        }

        pageBody.add(
                new ListView<>("locaties",
                        LoadableDetachableModel.of(() -> marriageIntakeService.findBeschikbareLocaties(dossierId))) {
                    @Override
                    protected void populateItem(ListItem<BeschikbareLocatieDto> item) {
                        BeschikbareLocatieDto locatie = item.getModelObject();
                        boolean hasFoto = isAllowedImageUrl(locatie.fotoUrl());
                        boolean hasDetailUrl = isHttpUrl(locatie.detailUrl());
                        WebMarkupContainer vrijeLocatie = new WebMarkupContainer("vrijeLocatie");
                        vrijeLocatie.setVisible(locatie.vrijeLocatie());
                        if (locatie.vrijeLocatie()) {
                            vrijeLocatie.add(new VrijeTrouwlocatieForm("vrijeTrouwlocatieForm"));
                        }
                        item.add(
                                new ExternalImage("foto", Model.of(hasFoto ? opgeslagenUrl(locatie.fotoUrl().trim()) : ""))
                                        .add(AttributeModifier.replace("alt", locatie.naam()))
                                        .setVisible(hasFoto),
                                new Label("naam", locatie.naam()),
                                new Label("omschrijving",
                                        Model.of(locatie.omschrijving() != null
                                                ? Jsoup.clean(locatie.omschrijving(), Safelist.basic()) : ""))
                                        .setEscapeModelStrings(false)
                                        .setVisible(locatie.omschrijving() != null
                                                && !locatie.omschrijving().isBlank()),
                                new Label("prijs", Model.of(locatie.prijs() == null
                                        ? "" : "€ " + locatie.prijs().format()))
                                        .setVisible(locatie.prijs() != null),
                                new ExternalLink("meerInfo",
                                        Model.of(hasDetailUrl ? locatie.detailUrl().trim() : ""))
                                        .add(new Label("meerInfoLabel",
                                                new ResourceModel("locatie.kiezen.locatie.meer.informatie")))
                                        .setVisible(hasDetailUrl),
                                vrijeLocatie,
                                new Link<Void>("kies") {
                                    @Override
                                    public void onClick() {
                                        marriageIntakeService.kiesLocatie(dossierId, locatie.id());
                                        DeDagPage.respond(dossierId);
                                    }
                                }.add(new Label("kiesLabel",
                                        new StringResourceModel("locatie.kiezen.locatie.kies", item)
                                                .setParameters(locatie.naam())))
                                        .setVisible(!locatie.vrijeLocatie())
                        );
                    }
                },
                new Link<Void>("terugLink") {
                    @Override
                    public void onClick() {
                        DeDagPage.respond(dossierId);
                    }
                }.add(new Label("terugLabel", new ResourceModel("locatie.kiezen.terug")))
        );
    }

    private static boolean isHttpUrl(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }

        try {
            URI uri = URI.create(value.trim());
            return uri.isAbsolute()
                    && uri.getHost() != null
                    && ("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean isAllowedImageUrl(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(value.trim());
            return !uri.isAbsolute() || isHttpUrl(value);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private class VrijeTrouwlocatieForm extends Form<VrijeTrouwlocatieFormDto> {

        VrijeTrouwlocatieForm(String id) {
            super(id, Model.of(marriageIntakeService.findVrijeTrouwlocatie(dossierId)
                    .map(VrijeTrouwlocatieFormDto::vanDto)
                    .orElseGet(VrijeTrouwlocatieFormDto::new)));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            IModel<VrijeTrouwlocatieFormDto> model = getModel();
            RdButton kiesVrijeLocatie = new RdButton("opslaan",
                    new ResourceModel("locatie.kiezen.vrije.opslaan"));
            kiesVrijeLocatie.setAppearance(RdButtonAppearance.PRIMARY_ACTION);
            RdFormFieldTextInput<String> naam = new RdFormFieldTextInput<>("naam",
                    LambdaModel.of(model, VrijeTrouwlocatieFormDto::getNaam, VrijeTrouwlocatieFormDto::setNaam),
                    new ResourceModel("locatie.kiezen.vrije.naam")).setRequired(true)
                    .withTextInput(ToonValidatieBijWijziging::opTekstveld);
            naam.getTextField().add(AttributeModifier.replace("required", "required"));
            RdFormFieldTextInput<String> adres = new RdFormFieldTextInput<>("adres",
                    LambdaModel.of(model, VrijeTrouwlocatieFormDto::getAdres, VrijeTrouwlocatieFormDto::setAdres),
                    new ResourceModel("locatie.kiezen.vrije.adres")).setRequired(true)
                    .withTextInput(ToonValidatieBijWijziging::opTekstveld);
            adres.getTextField().add(AttributeModifier.replace("required", "required"));
            RdFormFieldTextInput<Telefoonnummer> telefoonnummer = new RdFormFieldTextInput<>("telefoonnummer",
                    LambdaModel.of(model, VrijeTrouwlocatieFormDto::getTelefoonnummer,
                            VrijeTrouwlocatieFormDto::setTelefoonnummer),
                    new ResourceModel("locatie.kiezen.vrije.telefoonnummer"))
                    .setModelType(Telefoonnummer.class)
                    .setRequired(true)
                    .withTextInput(ToonValidatieBijWijziging::opTekstveld);
            telefoonnummer.getTextField().add(AttributeModifier.replace("required", "required"));
            add(
                    naam,
                    adres,
                    telefoonnummer,
                    new RdFormFieldTextInput<>("contactpersoon",
                            LambdaModel.of(model, VrijeTrouwlocatieFormDto::getContactpersoon,
                                    VrijeTrouwlocatieFormDto::setContactpersoon),
                            new ResourceModel("locatie.kiezen.vrije.contactpersoon"))
                            .withTextInput(ToonValidatieBijWijziging::opTekstveld),
                    kiesVrijeLocatie
            );
        }

        @Override
        protected void onSubmit() {
            marriageIntakeService.slaVrijeTrouwlocatieOp(dossierId, getModelObject().naarDto());
            DeDagPage.respond(dossierId);
        }
    }
}
