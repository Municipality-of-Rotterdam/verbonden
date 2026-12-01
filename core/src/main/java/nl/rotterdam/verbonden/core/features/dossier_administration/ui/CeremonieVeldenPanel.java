package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldSelect;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.form.AjaxFormComponentUpdatingBehavior;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.wicketstuff.minis.behavior.VisibleModelBehavior;

import java.util.List;

final class CeremonieVeldenPanel extends Panel {

    private final IModel<CeremonieFormDto> model;
    private final List<ListLocatieDto> alleLocaties;

    CeremonieVeldenPanel(String id, IModel<CeremonieFormDto> model, List<ListLocatieDto> alleLocaties) {
        super(id, model);
        this.model = model;
        this.alleLocaties = alleLocaties;
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        WebMarkupContainer locatieKeuze = new WebMarkupContainer("locatieKeuze");
        locatieKeuze.setOutputMarkupId(true);
        locatieKeuze.setOutputMarkupPlaceholderTag(true);
        WebMarkupContainer vrijeLocatieVelden = new WebMarkupContainer("vrijeLocatieVelden");
        vrijeLocatieVelden.add(
                new RdFormFieldTextInput<>("vrijeLocatieNaam",
                        LambdaModel.of(model, CeremonieFormDto::getVrijeLocatieNaam,
                                CeremonieFormDto::setVrijeLocatieNaam),
                        Model.of("Naam van de locatie"))
                        .setRequired(true),
                new RdFormFieldTextInput<>("vrijeLocatieAdres",
                        LambdaModel.of(model, CeremonieFormDto::getVrijeLocatieAdres,
                                CeremonieFormDto::setVrijeLocatieAdres),
                        Model.of("Adres van de locatie"))
                        .setRequired(true),
                new RdFormFieldTextInput<>("vrijeLocatieTelefoonnummer",
                        LambdaModel.of(model, CeremonieFormDto::getVrijeLocatieTelefoonnummer,
                                CeremonieFormDto::setVrijeLocatieTelefoonnummer),
                        Model.of("Telefoonnummer van de locatie"))
                        .setModelType(Telefoonnummer.class)
                        .setRequired(true),
                new RdFormFieldTextInput<>("vrijeLocatieContactpersoon",
                        LambdaModel.of(model, CeremonieFormDto::getVrijeLocatieContactpersoon,
                                CeremonieFormDto::setVrijeLocatieContactpersoon),
                        Model.of("Contactpersoon (optioneel)"))
        );
        vrijeLocatieVelden.add(new VisibleModelBehavior(model.map(f ->
                f.getLocatie() != null && f.getLocatie().vrijeLocatie())));

        RdFormFieldSelect<ListLocatieDto> locatie = new RdFormFieldSelect<>("locatie",
                LambdaModel.of(model, CeremonieFormDto::getLocatie, CeremonieFormDto::setLocatie),
                Model.of("Trouwlocatie"),
                alleLocaties,
                new LambdaChoiceRenderer<>(ListLocatieDto::naam, ListLocatieDto::id))
                .setRequired(true);
        locatie.getInput().add(new AjaxFormComponentUpdatingBehavior("change") {
            @Override
            protected void onUpdate(AjaxRequestTarget target) {
                target.add(locatieKeuze);
            }
        });

        RdFormFieldSelect<CeremonieSoort> ceremonieSoort = new RdFormFieldSelect<>("ceremonieSoort",
                LambdaModel.of(model, CeremonieFormDto::getCeremonieSoort, CeremonieFormDto::setCeremonieSoort),
                Model.of("Ceremonie"),
                List.of(CeremonieSoort.values()),
                new LambdaChoiceRenderer<>(CeremonieSoort::getLabel, CeremonieSoort::name))
                .setRequired(true);
        ceremonieSoort.getInput().add(new AjaxFormComponentUpdatingBehavior("change") {
            @Override
            protected void onUpdate(AjaxRequestTarget target) {
                target.add(locatieKeuze);
            }
        });

        locatieKeuze.add(
                locatie,
                vrijeLocatieVelden
        );
        locatieKeuze.add(new VisibleModelBehavior(model.map(f -> f.getCeremonieSoort() == CeremonieSoort.GROOT)));

        add(
                new RdFormFieldSelect<>("registratieType",
                        LambdaModel.of(model, CeremonieFormDto::getRegistratieType, CeremonieFormDto::setRegistratieType),
                        Model.of("Soort registratie"),
                        List.of(RegistratieType.values()),
                        new LambdaChoiceRenderer<>(RegistratieType::getLabel, RegistratieType::name))
                        .setRequired(true),
                ceremonieSoort,
                new RdFormFieldSelect<>("taal",
                        LambdaModel.of(model, CeremonieFormDto::getTaal, CeremonieFormDto::setTaal),
                        Model.of("Taal van de ceremonie"),
                        List.of(CeremonieTaal.values()),
                        new LambdaChoiceRenderer<>(CeremonieTaal::getLabel, CeremonieTaal::name))
                        .setRequired(true),
                new RdFormFieldTextInput<>("aantalBezoekers",
                        LambdaModel.of(model, CeremonieFormDto::getAantalBezoekers,
                                CeremonieFormDto::setAantalBezoekers),
                        Model.of("Aantal bezoekers"),
                        Model.of("Minimaal 4 bij een klein en 6 bij een middelgroot of groot huwelijk. "
                                + "Maximaal 8 bij een klein, 16 bij een middelgroot en 100 bij een groot huwelijk"))
                        .setHtmlInputType("number")
                        .setModelType(Integer.class)
                        .setRequired(true),
                locatieKeuze
        );
    }
}
