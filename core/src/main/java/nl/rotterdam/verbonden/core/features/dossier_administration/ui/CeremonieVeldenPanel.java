package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldSelect;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ListMarriageTypeDto;
import nl.rotterdam.verbonden.core.ui.ToonValidatieBijWijziging;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.form.AjaxFormComponentUpdatingBehavior;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.wicketstuff.minis.behavior.VisibleModelBehavior;

import java.text.MessageFormat;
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

        IModel<String> bezoekersUitleg = model.map(form -> {
            ListMarriageTypeDto type = form.getHuwelijkstype();
            if (type == null) {
                return "";
            }
            if (type.soort() == CeremonieSoort.KLEIN) {
                return getString(form.getTaal() == CeremonieTaal.ANDERS
                        ? "extras.bezoekers.klein.tolk" : "extras.bezoekers.klein");
            }
            return MessageFormat.format(getString("extras.bezoekers.maximum"),
                    type.soort().getMinAantalBezoekers(), type.soort().getMaxAantalBezoekers());
        });
        RdFormFieldTextInput<Integer> aantalBezoekers = new RdFormFieldTextInput<>("aantalBezoekers",
                LambdaModel.of(model, CeremonieFormDto::getAantalBezoekers, CeremonieFormDto::setAantalBezoekers),
                Model.of("Aantal bezoekers"),
                bezoekersUitleg);
        aantalBezoekers.setHtmlInputType("number")
                .setModelType(Integer.class)
                .setRequired(true)
                .withTextInput((input, veld) -> input.add(new AjaxFormComponentUpdatingBehavior("blur") {
                    @Override
                    protected void onUpdate(AjaxRequestTarget target) {
                        AantalBezoekersValidator.valideer(veld.getTextField(),
                                model.getObject().getHuwelijkstype(), veld.getTextField().getModelObject());
                        target.add(veld);
                    }

                    @Override
                    protected void onError(AjaxRequestTarget target, RuntimeException e) {
                        target.add(veld);
                    }
                }));
        aantalBezoekers.setOutputMarkupPlaceholderTag(true);
        aantalBezoekers.add(new VisibleModelBehavior(model.map(form ->
                form.getHuwelijkstype() != null
                        && form.getHuwelijkstype().soort() != CeremonieSoort.KLEIN)));
        Label aantalBezoekersKleinUitleg = new Label("aantalBezoekersKleinUitleg", bezoekersUitleg);
        aantalBezoekersKleinUitleg.setOutputMarkupPlaceholderTag(true);
        aantalBezoekersKleinUitleg.add(new VisibleModelBehavior(model.map(form ->
                form.getHuwelijkstype() != null
                        && form.getHuwelijkstype().soort() == CeremonieSoort.KLEIN)));

        RdFormFieldSelect<ListMarriageTypeDto> huwelijkstype = new RdFormFieldSelect<>("huwelijkstype",
                LambdaModel.of(model, CeremonieFormDto::getHuwelijkstype, CeremonieFormDto::setHuwelijkstype),
                Model.of("Huwelijkstype"),
                huwelijkstypen,
                new LambdaChoiceRenderer<>(ListMarriageTypeDto::titel, t -> Long.toString(t.id())))
                .setRequired(true);
        huwelijkstype.getInput().add(new ToonValidatieBijWijziging(
                huwelijkstype, locatieKeuze, aantalBezoekers, aantalBezoekersKleinUitleg));

        RdFormFieldSelect<CeremonieTaal> taal = new RdFormFieldSelect<>("taal",
                LambdaModel.of(model, CeremonieFormDto::getTaal, CeremonieFormDto::setTaal),
                Model.of("Taal van de ceremonie"),
                List.of(CeremonieTaal.values()),
                new LambdaChoiceRenderer<>(CeremonieTaal::getLabel, (CeremonieTaal t) -> t.name()))
                .setRequired(true);
        taal.getInput().add(new ToonValidatieBijWijziging(taal, aantalBezoekers, aantalBezoekersKleinUitleg));

        locatieKeuze.add(
                locatie,
                vrijeLocatieVelden
        );
        locatieKeuze.add(new VisibleModelBehavior(model.map(CeremonieFormDto::isGroot)));

        // Bewust lambdas in plaats van RegistratieType::name en CeremonieTaal::name: beide verwijzen naar Enum.name(),
        // en na serialisatie van de pagina kan Java die twee method references niet meer uit elkaar houden.
        add(
                metValidatieBijWijziging(new RdFormFieldSelect<>("registratieType",
                        LambdaModel.of(model, CeremonieFormDto::getRegistratieType, CeremonieFormDto::setRegistratieType),
                        Model.of("Soort registratie"),
                        List.of(RegistratieType.values()),
                        new LambdaChoiceRenderer<>(RegistratieType::getLabel, (RegistratieType t) -> t.name()))
                        .setRequired(true)),
                huwelijkstype,
                taal,
                aantalBezoekersKleinUitleg,
                aantalBezoekers,
                locatieKeuze
        );
        findParent(Form.class).add(new AantalBezoekersValidator(huwelijkstype.getInput(), aantalBezoekers.getTextField()));
    }

    private static <T> RdFormFieldSelect<T> metValidatieBijWijziging(RdFormFieldSelect<T> veld) {
        veld.getInput().add(new ToonValidatieBijWijziging(veld));
        return veld;
    }
}
