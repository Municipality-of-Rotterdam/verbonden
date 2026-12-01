package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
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
            super(id, Model.of(CeremonieFormDto.vanDto(dossier, locationAdministrationService.findAllLocaties())));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(
                    new CeremonieVeldenPanel("ceremonie", getModel(), locationAdministrationService.findAllLocaties()),
                    new RdButton("opslaan", Model.of("Opslaan"))
            );
        }

        @Override
        protected void onSubmit() {
            CeremonieFormDto f = getModelObject();
            if (f.getAantalBezoekers() == null || f.getCeremonieSoort() == null) {
                return;
            }
            if (f.getAantalBezoekers() < f.getCeremonieSoort().getMinAantalBezoekers() || f.getAantalBezoekers() > f.getCeremonieSoort().getMaxAantalBezoekers()) {
                error("Bij een " + f.getCeremonieSoort().getLabel().toLowerCase() + " huwelijk komen minimaal "
                        + f.getCeremonieSoort().getMinAantalBezoekers() + " en maximaal "
                        + f.getCeremonieSoort().getMaxAantalBezoekers() + " bezoekers.");
                return;
            }
            dossierAdministrationService.updateCeremonie(dossierId,
                    new ChangeCeremonieDto(f.getRegistratieType(), f.getCeremonieSoort(), f.getTaal(),
                            f.getAantalBezoekers(), f.getLocatieId(), f.naarVrijeTrouwlocatieDto()));
            naarDetailPagina();
        }
    }
}
