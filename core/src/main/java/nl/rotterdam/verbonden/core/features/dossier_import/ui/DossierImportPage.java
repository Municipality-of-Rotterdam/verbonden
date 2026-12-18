package nl.rotterdam.verbonden.core.features.dossier_import.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldFileUpload;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierAdministrationPage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierDetailPage;
import nl.rotterdam.verbonden.core.features.dossier_import.application.DossierImportService;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.DossierImportResultaat;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.ImportRijResultaat;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.ImportRijResultaat.Uitkomst;
import nl.rotterdam.verbonden.core.identity.Roles;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeInstantiation;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.upload.FileUpload;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.link.Link;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.html.panel.Fragment;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.util.ListModel;
import org.apache.wicket.request.handler.resource.ResourceStreamRequestHandler;
import org.apache.wicket.request.resource.ContentDisposition;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.apache.wicket.util.lang.Bytes;
import org.apache.wicket.util.resource.AbstractResourceStreamWriter;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

/**
 * Importeert dossiers uit een Excel-bestand. Eerst controleren, dan importeren: de knop Importeren verschijnt pas
 * als de controle geen fouten vond, en importeert het gecontroleerde bestand.
 */
@AuthorizeInstantiation({Roles.BEHEER, Roles.SUPERUSER})
public class DossierImportPage extends AdministrationBasePage {

    private static final String EXCEL_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @SpringBean
    private DossierImportService dossierImportService;

    /** Het laatst gecontroleerde bestand, zodat Importeren het niet opnieuw hoeft te uploaden. */
    private byte[] gecontroleerdBestand;

    private final Model<DossierImportResultaat> resultaatModel = Model.of();

    public DossierImportPage() {
        FeedbackPanel feedback = new FeedbackPanel("feedback");
        pageBody.add(
                new BookmarkablePageLink<>("terugLink", DossierAdministrationPage.class),
                new TemplateLink("templateLink"),
                feedback,
                new ImportForm("importForm"),
                new ResultaatPanel("resultaat")
        );
    }

    private class TemplateLink extends Link<Void> {

        TemplateLink(String id) {
            super(id);
        }

        @Override
        public void onClick() {
            byte[] template = dossierImportService.maakTemplate();
            AbstractResourceStreamWriter stream = new AbstractResourceStreamWriter() {
                @Override
                public void write(OutputStream output) throws IOException {
                    output.write(template);
                }

                @Override
                public String getContentType() {
                    return EXCEL_CONTENT_TYPE;
                }
            };
            getRequestCycle().scheduleRequestHandlerAfterCurrent(
                    new ResourceStreamRequestHandler(stream, "import-dossiers-template.xlsx")
                            .setContentDisposition(ContentDisposition.ATTACHMENT));
        }
    }

    private class ImportForm extends Form<Void> {

        private final RdFormFieldFileUpload bestand =
                new RdFormFieldFileUpload("bestand", new ListModel<>(), Model.of("Excel-bestand (.xlsx of .xlsm)"));

        ImportForm(String id) {
            super(id);
            setMultiPart(true);
            setMaxSize(Bytes.megabytes(20));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(
                    bestand,
                    new ControlerenButton("controleren"),
                    new ImporterenButton("importeren")
            );
        }

        private void controleer() {
            FileUpload upload = bestand.getFileUpload();
            if (upload == null) {
                error("Kies een Excel-bestand.");
                return;
            }
            String naam = upload.getClientFileName().toLowerCase(Locale.ROOT);
            if (!naam.endsWith(".xlsx") && !naam.endsWith(".xlsm")) {
                error("Kies een Excel-bestand (.xlsx of .xlsm).");
                return;
            }
            byte[] inhoud = upload.getBytes();
            DossierImportResultaat resultaat = dossierImportService.controleer(inhoud);
            resultaatModel.setObject(resultaat);
            gecontroleerdBestand = resultaat.heeftFouten() ? null : inhoud;
        }

        private void importeer() {
            DossierImportResultaat resultaat = dossierImportService.importeer(gecontroleerdBestand);
            resultaatModel.setObject(resultaat);
            gecontroleerdBestand = null;
            if (!resultaat.geimporteerd()) {
                error("Het bestand is niet geïmporteerd: er zijn fouten gevonden. Verbeter ze en controleer opnieuw.");
            }
        }
    }

    private class ControlerenButton extends RdButton {

        ControlerenButton(String id) {
            super(id, Model.of("Controleren"));
        }

        @Override
        public void onSubmit() {
            ((ImportForm) getForm()).controleer();
        }
    }

    private class ImporterenButton extends RdButton {

        ImporterenButton(String id) {
            super(id, Model.of("Importeren"));
        }

        @Override
        public void onSubmit() {
            ((ImportForm) getForm()).importeer();
        }

        @Override
        protected void onConfigure() {
            super.onConfigure();
            DossierImportResultaat resultaat = resultaatModel.getObject();
            setVisible(gecontroleerdBestand != null && resultaat != null && resultaat.aantal(Uitkomst.NIEUW) > 0);
        }
    }

    /**
     * Wat de laatste controle of import opleverde.
     */
    private class ResultaatPanel extends WebMarkupContainer {

        ResultaatPanel(String id) {
            super(id);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(
                    new Label("samenvatting", resultaatModel.map(DossierImportPage::samenvatting)),
                    new ListView<>("bestandsfouten", resultaatModel.map(DossierImportResultaat::bestandsfouten)) {
                        @Override
                        protected void populateItem(ListItem<String> item) {
                            item.add(new Label("fout", item.getModel()));
                        }
                    },
                    new ListView<>("rijen", resultaatModel.map(DossierImportResultaat::rijen)) {
                        @Override
                        protected void populateItem(ListItem<ImportRijResultaat> item) {
                            ImportRijResultaat rij = item.getModelObject();
                            boolean geimporteerd = resultaatModel.getObject().geimporteerd();
                            item.add(
                                    new Label("rij", rij.rij()),
                                    rij.dossierId() == null
                                            ? new Label("dossiernummer", rij.dossiernummer())
                                            : new DossierLinkFragment("dossiernummer", rij),
                                    new Label("uitkomst", uitkomst(rij.uitkomst(), geimporteerd)),
                                    new ListView<>("meldingen", rij.meldingen()) {
                                        @Override
                                        protected void populateItem(ListItem<String> melding) {
                                            melding.add(new Label("melding", melding.getModel()));
                                        }
                                    });
                        }
                    }
            );
        }

        @Override
        protected void onConfigure() {
            super.onConfigure();
            setVisible(resultaatModel.getObject() != null);
        }
    }

    private class DossierLinkFragment extends Fragment {

        DossierLinkFragment(String id, ImportRijResultaat rij) {
            super(id, "dossierLinkFragment", DossierImportPage.this);
            BookmarkablePageLink<Void> link = new BookmarkablePageLink<>("link", DossierDetailPage.class,
                    DossierDetailPage.parametersVoor(rij.dossierId()));
            link.add(new Label("dossiernummer", rij.dossiernummer()));
            add(link);
        }
    }

    private static String samenvatting(DossierImportResultaat resultaat) {
        if (!resultaat.bestandsfouten().isEmpty()) {
            return "Het bestand kan niet worden verwerkt. Er is niets opgeslagen.";
        }
        long nieuw = resultaat.aantal(Uitkomst.NIEUW);
        long bestondAl = resultaat.aantal(Uitkomst.BESTOND_AL);
        long fout = resultaat.aantal(Uitkomst.FOUT);
        String bestaand = bestondAl + (bestondAl == 1 ? " dossier bestond al" : " dossiers bestonden al");
        if (resultaat.geimporteerd()) {
            return "Import voltooid: " + nieuw + (nieuw == 1 ? " dossier" : " dossiers") + " geïmporteerd, "
                    + bestaand + ".";
        }
        String telling = "Controle: " + nieuw + (nieuw == 1 ? " nieuw dossier, " : " nieuwe dossiers, ") + bestaand
                + ", " + fout + (fout == 1 ? " rij" : " rijen") + " met fouten.";
        if (fout > 0) {
            return telling + " Er is niets opgeslagen. Verbeter de fouten en controleer opnieuw.";
        }
        return nieuw > 0
                ? telling + " Er is nog niets opgeslagen. Klik op Importeren om de nieuwe dossiers op te slaan."
                : telling + " Er is niets te importeren.";
    }

    private String uitkomst(Uitkomst uitkomst, boolean geimporteerd) {
        return switch (uitkomst) {
            case NIEUW -> geimporteerd ? "Geïmporteerd" : "Nieuw";
            case BESTOND_AL -> "Bestond al; eventuele aanpassingen zijn niet verwerkt";
            case FOUT -> "Fout";
            case VOORBEELDRIJ -> getString("dossierImport.uitkomst.voorbeeldrij");
        };
    }
}
