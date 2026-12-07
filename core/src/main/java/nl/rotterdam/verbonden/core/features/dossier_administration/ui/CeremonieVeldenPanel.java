package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldSelect;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ListMarriageTypeDto;
import nl.rotterdam.verbonden.core.ui.ToonValidatieBijWijziging;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.form.AjaxFormComponentUpdatingBehavior;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.FormComponent;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.form.validation.AbstractFormValidator;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.wicketstuff.minis.behavior.VisibleModelBehavior;

import java.util.List;

final class CeremonieVeldenPanel extends Panel {

    private final IModel<CeremonieFormDto> model;
    private final List<ListMarriageTypeDto> huwelijkstypen;
    private final List<ListLocatieDto> alleLocaties;

    CeremonieVeldenPanel(String id, IModel<CeremonieFormDto> model, List<ListMarriageTypeDto> huwelijkstypen,
                         List<ListLocatieDto> alleLocaties) {
        super(id, model);
        this.model = model;
        this.huwelijkstypen = huwelijkstypen;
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
                        .setRequired(true)
                        .withTextInput(ToonValidatieBijWijziging::bijVerlaten),
                new RdFormFieldTextInput<>("vrijeLocatieAdres",
                        LambdaModel.of(model, CeremonieFormDto::getVrijeLocatieAdres,
                                CeremonieFormDto::setVrijeLocatieAdres),
                        Model.of("Adres van de locatie"))
                        .setRequired(true)
                        .withTextInput(ToonValidatieBijWijziging::bijVerlaten),
                new RdFormFieldTextInput<>("vrijeLocatieTelefoonnummer",
                        LambdaModel.of(model, CeremonieFormDto::getVrijeLocatieTelefoonnummer,
                                CeremonieFormDto::setVrijeLocatieTelefoonnummer),
                        Model.of("Telefoonnummer van de locatie"))
                        .setModelType(Telefoonnummer.class)
                        .setRequired(true)
                        .withTextInput(ToonValidatieBijWijziging::bijVerlaten),
                new RdFormFieldTextInput<>("vrijeLocatieContactpersoon",
                        LambdaModel.of(model, CeremonieFormDto::getVrijeLocatieContactpersoon,
                                CeremonieFormDto::setVrijeLocatieContactpersoon),
                        Model.of("Contactpersoon (optioneel)"))
                        .withTextInput(ToonValidatieBijWijziging::bijVerlaten)
        );
        vrijeLocatieVelden.add(new VisibleModelBehavior(model.map(f ->
                f.getLocatie() != null && f.getLocatie().vrijeLocatie())));

        RdFormFieldSelect<ListLocatieDto> locatie = new RdFormFieldSelect<>("locatie",
                LambdaModel.of(model, CeremonieFormDto::getLocatie, CeremonieFormDto::setLocatie),
                Model.of("Trouwlocatie"),
                alleLocaties,
                new LambdaChoiceRenderer<>(ListLocatieDto::naam, ListLocatieDto::id))
                .setRequired(true);
        locatie.getInput().add(new ToonValidatieBijWijziging(locatie, locatieKeuze));

        RdFormFieldSelect<ListMarriageTypeDto> huwelijkstype = new RdFormFieldSelect<>("huwelijkstype",
                LambdaModel.of(model, CeremonieFormDto::getHuwelijkstype, CeremonieFormDto::setHuwelijkstype),
                Model.of("Huwelijkstype"),
                huwelijkstypen,
                new LambdaChoiceRenderer<>(ListMarriageTypeDto::titel, t -> Long.toString(t.id())))
                .setRequired(true);
        huwelijkstype.getInput().add(new ToonValidatieBijWijziging(huwelijkstype, locatieKeuze));

        RdFormFieldTextInput<Integer> aantalBezoekers = new RdFormFieldTextInput<>("aantalBezoekers",
                LambdaModel.of(model, CeremonieFormDto::getAantalBezoekers, CeremonieFormDto::setAantalBezoekers),
                Model.of("Aantal bezoekers"),
                Model.of("Minimaal 4 bij een klein en 6 bij een middelgroot of groot huwelijk. "
                        + "Maximaal 8 bij een klein, 16 bij een middelgroot en 100 bij een groot huwelijk"))
                .setHtmlInputType("number")
                .setModelType(Integer.class)
                .setRequired(true)
                .withTextInput((input, veld) -> input.add(new AjaxFormComponentUpdatingBehavior("blur") {
                    @Override
                    protected void onUpdate(AjaxRequestTarget target) {
                        valideerAantalBezoekers(veld.getTextField(), model.getObject().getHuwelijkstype(),
                                veld.getTextField().getModelObject());
                        target.add(veld);
                    }

                    @Override
                    protected void onError(AjaxRequestTarget target, RuntimeException e) {
                        target.add(veld);
                    }
                }));
        findParent(Form.class).add(new AbstractFormValidator() {
            @Override
            public FormComponent<?>[] getDependentFormComponents() {
                return new FormComponent<?>[]{huwelijkstype.getInput(), aantalBezoekers.getTextField()};
            }

            @Override
            public void validate(Form<?> form) {
                valideerAantalBezoekers(aantalBezoekers.getTextField(), huwelijkstype.getInput().getConvertedInput(),
                        aantalBezoekers.getTextField().getConvertedInput());
            }
        });

        locatieKeuze.add(
                locatie,
                vrijeLocatieVelden
        );
        locatieKeuze.add(new VisibleModelBehavior(model.map(CeremonieFormDto::isGroot)));

        add(
                metValidatieBijWijziging(new RdFormFieldSelect<>("registratieType",
                        LambdaModel.of(model, CeremonieFormDto::getRegistratieType, CeremonieFormDto::setRegistratieType),
                        Model.of("Soort registratie"),
                        List.of(RegistratieType.values()),
                        new LambdaChoiceRenderer<>(RegistratieType::getLabel, RegistratieType::name))
                        .setRequired(true)),
                huwelijkstype,
                metValidatieBijWijziging(new RdFormFieldSelect<>("taal",
                        LambdaModel.of(model, CeremonieFormDto::getTaal, CeremonieFormDto::setTaal),
                        Model.of("Taal van de ceremonie"),
                        List.of(CeremonieTaal.values()),
                        new LambdaChoiceRenderer<>(CeremonieTaal::getLabel, CeremonieTaal::name))
                        .setRequired(true)),
                aantalBezoekers,
                locatieKeuze
        );
    }

    private static void valideerAantalBezoekers(FormComponent<Integer> veld, ListMarriageTypeDto type, Integer aantal) {
        if (type != null && aantal != null) {
            CeremonieSoort soort = type.soort();
            if (aantal < soort.getMinAantalBezoekers() || aantal > soort.getMaxAantalBezoekers()) {
                veld.error("Bij een " + soort.getLabel().toLowerCase(java.util.Locale.ROOT) + " huwelijk komen minimaal "
                        + soort.getMinAantalBezoekers() + " en maximaal " + soort.getMaxAantalBezoekers() + " bezoekers.");
            }
        }
    }

    private static <T> RdFormFieldSelect<T> metValidatieBijWijziging(RdFormFieldSelect<T> veld) {
        veld.getInput().add(new ToonValidatieBijWijziging(veld));
        return veld;
    }
}
