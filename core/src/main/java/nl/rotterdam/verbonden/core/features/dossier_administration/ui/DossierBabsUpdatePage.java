package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import nl.rotterdam.verbonden.core.domain.PersonFullName;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.BabsKeuzeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BabsKeuzeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BabsVoorkeurenDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.BabsFormDto;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.DropDownChoice;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.springframework.dao.OptimisticLockingFailureException;

public class DossierBabsUpdatePage extends DossierBeheerBasePage {
    @SpringBean private BabsKeuzeService babsService;
    private static final long EIGEN = -1;

    public DossierBabsUpdatePage(PageParameters params) {
        super(params);
    }

    @Override protected void onInitialize() {
        super.onInitialize();
        BabsVoorkeurenDto voorkeuren = babsService.vindVoorkeuren(dossierId);
        pageBody.add(new Label("titel", "Trouwambtenaar wijzigen"),
                new BookmarkablePageLink<>("terugLink", DossierDetailPage.class, parametersVoor(dossierId)),
                new FeedbackPanel("feedback"),
                new ChangeVoorkeurenForm(voorkeuren).setVisible(dossier.ceremonieSoort() == CeremonieSoort.GROOT),
                new ChangeToewijzingForm(voorkeuren));
    }

    private class ChangeVoorkeurenForm extends Form<BabsFormDto> {
        ChangeVoorkeurenForm(BabsVoorkeurenDto dto) { super("voorkeurenForm", Model.of(BabsFormDto.vanDto(dto))); }
        @Override protected void onInitialize() {
            super.onInitialize();
            IModel<BabsFormDto> m = getModel();
            List<BabsKeuzeDto> choices = babsService.vindAlleBabsen();
            var renderer = new LambdaChoiceRenderer<BabsKeuzeDto>(b -> b.naam().getValue(), b -> Long.toString(b.id()));
            add(new DropDownChoice<>("eigen", LambdaModel.of(m, BabsFormDto::getEigen, BabsFormDto::setEigen),
                            List.of(true, false), new LambdaChoiceRenderer<>(b -> b ? "Ja" : "Nee", b -> b.toString())).setNullValid(true),
                    new DropDownChoice<>("eerste", LambdaModel.of(m, BabsFormDto::getEerste, BabsFormDto::setEerste), choices, renderer).setNullValid(true),
                    new DropDownChoice<>("tweede", LambdaModel.of(m, BabsFormDto::getTweede, BabsFormDto::setTweede), choices, renderer).setNullValid(true),
                    new DropDownChoice<>("derde", LambdaModel.of(m, BabsFormDto::getDerde, BabsFormDto::setDerde), choices, renderer).setNullValid(true));
        }
        @Override protected void onSubmit() {
            try {
                babsService.wijzigAlsMedewerker(dossierId, getModelObject().naarDto());
                naarDetailPagina();
            } catch (IllegalArgumentException e) {
                error("Kies maximaal drie verschillende trouwambtenaren.");
            } catch (OptimisticLockingFailureException e) {
                error("De voorkeuren zijn intussen gewijzigd. Vernieuw de pagina en probeer het opnieuw.");
            }
        }
    }

    private class ChangeToewijzingForm extends Form<ToewijzingFormDto> {
        ChangeToewijzingForm(BabsVoorkeurenDto dto) {
            super("toewijzingForm", Model.of(new ToewijzingFormDto()));
            getModelObject().setBabs(dto.toegewezenEigen() ? eigenKeuze() : dto.toegewezen());
            getModelObject().setVersie(dto.versie());
        }
        @Override protected void onInitialize() {
            super.onInitialize();
            List<BabsKeuzeDto> choices = new ArrayList<>(babsService.vindAlleBabsen());
            if (Boolean.TRUE.equals(babsService.vindVoorkeuren(dossierId).eigen())) choices.add(eigenKeuze());
            add(new DropDownChoice<>("toegewezen", LambdaModel.of(getModel(), ToewijzingFormDto::getBabs, ToewijzingFormDto::setBabs),
                    choices, new LambdaChoiceRenderer<>(b -> b.naam().getValue(), b -> Long.toString(b.id()))).setNullValid(true));
        }
        @Override protected void onSubmit() {
            BabsKeuzeDto keuze = getModelObject().getBabs();
            try {
                babsService.wijsToe(dossierId, keuze == null || keuze.id() == EIGEN ? null : keuze.id(),
                        keuze != null && keuze.id() == EIGEN, getModelObject().getVersie());
                naarDetailPagina();
            } catch (IllegalArgumentException e) {
                error("Deze toewijzing is niet mogelijk.");
            } catch (OptimisticLockingFailureException e) {
                error("De toewijzing is intussen gewijzigd. Vernieuw de pagina en probeer het opnieuw.");
            }
        }
    }

    private static BabsKeuzeDto eigenKeuze() {
        return new BabsKeuzeDto(EIGEN, new PersonFullName("Eigen trouwambtenaar"), null);
    }

    private static class ToewijzingFormDto implements Serializable {
        private BabsKeuzeDto babs;
        private long versie;
        public BabsKeuzeDto getBabs() { return babs; }
        public void setBabs(BabsKeuzeDto babs) { this.babs = babs; }
        public long getVersie() { return versie; }
        public void setVersie(long versie) { this.versie = versie; }
    }
}
