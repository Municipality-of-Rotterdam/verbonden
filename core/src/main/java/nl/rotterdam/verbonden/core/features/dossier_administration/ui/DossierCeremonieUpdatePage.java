package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldSelect;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.application.MarriageTypeAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ListMarriageTypeDto;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

import java.util.List;

public class DossierCeremonieUpdatePage extends DossierBeheerBasePage {

    @SpringBean
    private MarriageTypeAdministrationService marriageTypeAdministrationService;

    public DossierCeremonieUpdatePage(PageParameters params) {
        super(params);
        pageBody.add(
                new Label("titel", "Ceremonie wijzigen - dossier " + dossierId),
                new BookmarkablePageLink<>("terugLink", DossierDetailPage.class, parametersVoor(dossierId, DossierTab.CEREMONIE)),
                new FeedbackPanel("feedback"),
                new ChangeCeremonieForm("ceremonieForm")
        );
    }

    private class ChangeCeremonieForm extends Form<CeremonieFormDto> {

        ChangeCeremonieForm(String id) {
            super(id, Model.of(CeremonieFormDto.vanDto(dossier, marriageTypeAdministrationService.findAll())));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            IModel<CeremonieFormDto> model = getModel();
            add(
                    new RdFormFieldSelect<>("registratieType",
                            LambdaModel.of(model, CeremonieFormDto::getRegistratieType, CeremonieFormDto::setRegistratieType),
                            Model.of("Soort registratie"),
                            List.of(RegistratieType.values()),
                            new LambdaChoiceRenderer<>(RegistratieType::getLabel, RegistratieType::name))
                            .setRequired(true),
                    new RdFormFieldSelect<>("huwelijkstype",
                            LambdaModel.of(model, CeremonieFormDto::getHuwelijkstype, CeremonieFormDto::setHuwelijkstype),
                            Model.of("Huwelijkstype"),
                            marriageTypeAdministrationService.findAll(),
                            new LambdaChoiceRenderer<>(ListMarriageTypeDto::titel, t -> Long.toString(t.id())))
                            .setRequired(true),
                    new RdFormFieldSelect<>("taal",
                            LambdaModel.of(model, CeremonieFormDto::getTaal, CeremonieFormDto::setTaal),
                            Model.of("Taal van de ceremonie"),
                            List.of(CeremonieTaal.values()),
                            new LambdaChoiceRenderer<>(CeremonieTaal::getLabel, CeremonieTaal::name))
                            .setRequired(true),
                    new RdFormFieldTextInput<>("aantalBezoekers",
                            LambdaModel.of(model, CeremonieFormDto::getAantalBezoekers, CeremonieFormDto::setAantalBezoekers),
                            Model.of("Aantal bezoekers"),
                            Model.of("Minimaal 4 bij een klein en 6 bij een middelgroot of groot huwelijk. Maximaal 8 bij een klein, 16 bij een middelgroot en 100 bij een groot huwelijk"))
                            .setHtmlInputType("number")
                            .setModelType(Integer.class)
                            .setRequired(true),
                    new RdButton("opslaan", Model.of("Opslaan"))
            );
        }

        @Override
        protected void onSubmit() {
            CeremonieFormDto f = getModelObject();
            CeremonieSoort soort = f.getHuwelijkstype().soort();
            if (f.getAantalBezoekers() < soort.getMinAantalBezoekers() || f.getAantalBezoekers() > soort.getMaxAantalBezoekers()) {
                error( "Bij een " + soort.getLabel().toLowerCase() + " huwelijk komen minimaal "
                        + soort.getMinAantalBezoekers() + " en maximaal "
                        + soort.getMaxAantalBezoekers() + " bezoekers.");
                return;
            }
            dossierAdministrationService.updateCeremonie(dossierId,
                    new ChangeCeremonieDto(f.getRegistratieType(), f.getHuwelijkstype().id(), f.getTaal(),
                            f.getAantalBezoekers()));
            naarDetailPagina(DossierTab.CEREMONIE);
        }
    }
}
