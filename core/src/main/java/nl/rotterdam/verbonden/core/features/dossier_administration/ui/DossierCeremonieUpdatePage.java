package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.application.MarriageTypeAdministrationService;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

public class DossierCeremonieUpdatePage extends DossierBeheerBasePage {

    @SpringBean
    private LocationAdministrationService locationAdministrationService;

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
            super(id, Model.of(CeremonieFormDto.vanDto(dossier, marriageTypeAdministrationService.findAll(),
                    locationAdministrationService.findAllLocaties())));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(
                    new CeremonieVeldenPanel("ceremonie", getModel(), marriageTypeAdministrationService.findAll(),
                            locationAdministrationService.findAllLocaties()),
                    new RdButton("opslaan", Model.of("Opslaan"))
            );
        }

        @Override
        protected void onSubmit() {
            CeremonieFormDto f = getModelObject();
            if (f.getAantalBezoekers() == null || f.getHuwelijkstype() == null) {
                return;
            }
            CeremonieSoort soort = f.getHuwelijkstype().soort();
            if (f.getAantalBezoekers() < soort.getMinAantalBezoekers() || f.getAantalBezoekers() > soort.getMaxAantalBezoekers()) {
                error("Bij een " + soort.getLabel().toLowerCase() + " huwelijk komen minimaal "
                        + soort.getMinAantalBezoekers() + " en maximaal "
                        + soort.getMaxAantalBezoekers() + " bezoekers.");
                return;
            }
            boolean afspraakBehouden = dossierAdministrationService.updateCeremonie(dossierId,
                    new ChangeCeremonieDto(f.getRegistratieType(), f.getHuwelijkstype().id(), f.getTaal(),
                            f.getAantalBezoekers(), f.getLocatieId(), f.naarVrijeTrouwlocatieDto()));
            if (!afspraakBehouden) {
                getSession().warn("Op de gekozen datum en tijd is geen tijdslot vrij voor deze ceremonie. "
                        + "De afspraak is vervallen: kies een nieuwe datum en tijd.");
            }
            naarDetailPagina(DossierTab.CEREMONIE);
        }
    }
}
