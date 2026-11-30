package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.rotterdam_extensions.wicket.components.rotterdam_icon.RotterdamIconBehavior;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlert;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlertType;
import nl.rotterdam.nl_design_system.wicket.components.button.RdAjaxButton;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButtonAppearance;
import nl.rotterdam.nl_design_system.wicket.components.dialog.RdDialogBorder;
import nl.rotterdam.nl_design_system.wicket.components.dialog.RdDialogHeadingLevel;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.nl_design_system.wicket.components.form_field_textarea.RdFormFieldTextArea;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldFileUpload;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldSelect;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;
import nl.rotterdam.verbonden.core.features.betaling_administration.domain.ListBetalingDto;
import nl.rotterdam.verbonden.core.features.betaling_administration.ui.BetalingAdministrationPage;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BestandNietToegestaanException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BetaalmutatieNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailPartnerDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBijlageType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietCompleetException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SidebarExtraItemDto;
import nl.rotterdam.nl_design_system.wicket.components.form_field_textarea.RdFormFieldTextArea;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.VrijeTrouwlocatieDto;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.Component;
import org.apache.wicket.ajax.AjaxEventBehavior;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.feedback.ContainerFeedbackMessageFilter;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.IFormSubmittingComponent;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.form.upload.FileUpload;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.link.ResourceLink;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.html.panel.Fragment;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.request.resource.AbstractResource;
import org.apache.wicket.request.resource.ContentDisposition;
import org.apache.wicket.util.lang.Bytes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Alle gegevens van één dossier, met links naar de pagina's om onderdelen te wijzigen, de acties die bij de
 * status horen, en de bestanden die medewerkers aan het dossier hebben toegevoegd.
 */
public class DossierDetailPage extends DossierBeheerBasePage {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter DATUM_TIJD = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    private static final Locale NEDERLAND = Locale.of("nl", "NL");

    /** De tab die bij het openen van de pagina gekozen was; acties in de samenvatting keren daarnaar terug. */
    private final DossierTab gekozenTab;

    public DossierDetailPage(PageParameters params) {
        super(params);
        gekozenTab = DossierTab.vanParameterwaarde(params.get(TAB).toOptionalString());

        List<DossierTabbedPanel.Tab> tabs = Arrays.stream(DossierTab.values())
                .<DossierTabbedPanel.Tab>map(TabInhoud::new)
                .toList();

        pageBody.add(
                new Label("titel", "Dossier " + dossierId),
                new BookmarkablePageLink<>("terugLink", DossierAdministrationPage.class),
                new ResourceLink<>("jsonLink", new DossierJsonResourceReference(), parametersVoor(dossierId)),
                new FeedbackPanel("feedback"),

                new Label("status", dossier.status().getLabel()),
                new Label("kanaal", dossier.kanaal().getLabel()),
                new Label("aangemaaktOp", datumTijd(dossier.aangemaaktOp())),
                new Label("aangemaaktDoor", "door " + dossier.aangemaaktDoor()).setVisible(dossier.aangemaaktDoor() != null),
                new Label("ingediendOp", datumTijd(dossier.ingediendOp())),
                new Label("nietCompleet", "Nog niet alles is ingevuld; het dossier kan nog niet worden ingediend.")
                        .setVisible(dossier.status() == DossierStatus.CONCEPT && !dossier.compleet()),
                new ActiesForm("actiesForm"),

                new BookmarkablePageLink<>("ceremonieWijzigen", DossierCeremonieUpdatePage.class, dossierParams),
                new Label("registratieType", dossier.registratieType().getLabel()),
                new Label("ceremonieSoort", dossier.ceremonieSoort().getLabel()),
                new Label("ceremoniePrijs", prijs(dossier.ceremoniePrijs())),
                new Label("locatie", tekst(dossier.locatieNaam())),
                vrijeLocatieDetails(),

                new BookmarkablePageLink<>("afspraakWijzigen", DossierAfspraakUpdatePage.class, dossierParams),
                new Label("datumTijdHuwelijk", dossier.datumTijdHuwelijk() != null
                        ? datumTijd(dossier.datumTijdHuwelijk()) : "Nog niet gekozen"),

                new PartnersListView("partners", dossier.partners()),
                new Label("partner2NietGekoppeld", "Partner 2 is nog niet aan het dossier gekoppeld.")
                        .setVisible(dossier.partners().size() < 2),

                new BookmarkablePageLink<>("getuigenWijzigen", DossierGetuigenUpdatePage.class, dossierParams),
                new Label("getuigenAantal", dossier.getuigen().stream().filter(g -> g.naam() != null).count()
                        + " van " + dossier.ceremonieSoort().getAantalGetuigen() + " ingevuld"),
                new ListView<>("getuigen", dossier.getuigen()) {
                    @Override
                    protected void populateItem(ListItem<GetuigeDto> item) {
                        item.add(new Label("naam", tekst(item.getModelObject().naam())));
                    }
                },

                new BookmarkablePageLink<>("extrasWijzigen", DossierExtrasUpdatePage.class, dossierParams),
                new ListView<>("extras", dossier.extras()) {
                    @Override
                    protected void populateItem(ListItem<SidebarExtraItemDto> item) {
                        item.add(new Label("naam", item.getModelObject().naam()),
                                new Label("prijs", item.getModelObject().prijs() != null
                                        ? prijs(item.getModelObject().prijs()) : ""));
                    }
                },
                new Label("geenExtras", "Geen extra's gekozen").setVisible(dossier.extras().isEmpty()),
                new Label("totaalPrijs", prijs(dossier.totaalPrijs())),

                new BestandenListView("bestanden", dossier.bestanden()),
                new Label("geenBestanden", "Er zijn nog geen bestanden toegevoegd.")
                        .setVisible(dossier.bestanden().isEmpty()),
                new BestandToevoegenForm("bestandToevoegenForm")
        );
    }

    private WebMarkupContainer vrijeLocatieDetails() {
        IModel<VrijeTrouwlocatieDto> vrijeLocatie = Model.of(dossier.vrijeTrouwlocatie());
        WebMarkupContainer details = new WebMarkupContainer("vrijeLocatieDetails");
        details.setVisible(vrijeLocatie.getObject() != null);
        details.add(
                new Label("vrijeLocatieAdres", vrijeLocatie.map(VrijeTrouwlocatieDto::adres)),
                new Label("vrijeLocatieTelefoonnummer",
                        vrijeLocatie.map(VrijeTrouwlocatieDto::telefoonnummer).map(Telefoonnummer::getValue)),
                new Label("vrijeLocatieContactpersoon",
                        vrijeLocatie.map(v -> tekst(v.contactpersoon()))),
                new Label("vrijeLocatieStatus",
                        vrijeLocatie.map(v -> v.goedgekeurd() ? "Goedgekeurd" : "Nog niet goedgekeurd")),
                new VrijeLocatieGoedkeurenForm("vrijeLocatieGoedkeurenForm")
                        .setVisible(vrijeLocatie.getObject() != null && !vrijeLocatie.getObject().goedgekeurd())
        );
        return details;
    }

    private class VrijeLocatieGoedkeurenForm extends Form<Void> {

        VrijeLocatieGoedkeurenForm(String id) {
            super(id);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(new RdButton("goedkeuren", Model.of("Vrije locatie goedkeuren")));
        }

        @Override
        protected void onSubmit() {
            dossierAdministrationService.keurVrijeTrouwlocatieGoed(dossierId);
            naarDetailPagina();
        }
    }

    /**
     * Indienen (een concept dat compleet is), en accepteren of afwijzen (een ingediend dossier).
     */
    private class ActiesForm extends Form<Void> {

        ActiesForm(String id) {
            super(id);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();

            RdButton indienen = new RdButton("indienen", Model.of("Indienen")) {
                @Override
                public void onSubmit() {
                    try {
                        dossierAdministrationService.dienIn(dossierId);
                        naarDetailPagina(gekozenTab);
                    } catch (DossierNietCompleetException e) {
                        error("Het dossier is nog niet compleet.");
                    }
                }
            };
            indienen.setAppearance(RdButtonAppearance.PRIMARY_ACTION);
            indienen.setVisible(dossier.status() == DossierStatus.CONCEPT && dossier.compleet());

            RdButton accepteren = new RdButton("accepteren", Model.of("Accepteren")) {
                @Override
                public void onSubmit() {
                    dossierAdministrationService.accepteer(dossierId);
                    naarDetailPagina(gekozenTab);
                }
            };
            accepteren.setAppearance(RdButtonAppearance.PRIMARY_ACTION);

            RdButton afwijzen = new RdButton("afwijzen", Model.of("Afwijzen")) {
                @Override
                public void onSubmit() {
                    dossierAdministrationService.wijsAf(dossierId);
                    naarDetailPagina(gekozenTab);
                }
            };
            afwijzen.setAppearance(RdButtonAppearance.SECONDARY_ACTION);

            RdButton annuleren = new RdButton("annuleren", Model.of("Annuleren")) {
                @Override
                public void onSubmit() {
                    dossierAdministrationService.annuleer(dossierId);
                    naarDetailPagina(gekozenTab);
                }
            };
            annuleren.setAppearance(RdButtonAppearance.SECONDARY_ACTION);
            annuleren.setVisible(dossier.status().isActief());

            boolean ingediend = dossier.status() == DossierStatus.INGEDIEND;
            accepteren.setVisible(ingediend);
            afwijzen.setVisible(ingediend);

            add(indienen, accepteren, afwijzen, annuleren);
        }
    }

    private class PartnersListView extends ListView<DetailPartnerDto> {

        PartnersListView(String id, List<DetailPartnerDto> partners) {
            super(id, partners);
        }

        @Override
        protected void populateItem(ListItem<DetailPartnerDto> item) {
            DetailPartnerDto partner = item.getModelObject();
            PartnerGegevensDto gegevens = partner.gegevens();
            boolean heeftBsn = gegevens.bsn() != null;

            item.add(
                    new Label("titel", "Partner " + gegevens.volgorde()),
                    new BookmarkablePageLink<>("wijzigen", DossierPartnerUpdatePage.class,
                            DossierPartnerUpdatePage.parametersVoor(dossierId, gegevens.volgorde())),
                    new Label("identificatieLabel", heeftBsn ? "BSN" : "Persoonsnummer (paspoort)"),
                    new Label("identificatie", heeftBsn
                            ? gegevens.bsn().getValue()
                            : gegevens.buitenlandsPersoonsnummer().getValue()),
                    new Label("bron", heeftBsn ? "Uit de BRP" : "Ingevoerd door medewerker (geen BSN)"),
                    new Label("achternaam", tekst(gegevens.achternaam())),
                    new Label("voornamen", tekst(gegevens.voornamen())),
                    new Label("geboortedatum", datum(gegevens.geboortedatum())),
                    new Label("geboorteplaats", tekst(gegevens.geboorteplaats())),
                    new Label("nationaliteit", tekst(gegevens.nationaliteit())),
                    new Label("burgerlijkeStaat", tekst(gegevens.burgerlijkeStaat())),
                    new Label("gekozenAchternaam", tekst(gegevens.gekozenAchternaam())),
                    new Label("telefoonnummer", gegevens.telefoonnummer() != null ? gegevens.telefoonnummer().getValue() : "-"),
                    new Label("emailadres", gegevens.emailadres() != null ? gegevens.emailadres().getValue() : "-"),
                    new Label("identiteit", partner.identiteitGecontroleerdDoor() != null
                            ? "Gecontroleerd door " + partner.identiteitGecontroleerdDoor()
                              + " op " + datumTijd(partner.identiteitGecontroleerdOp())
                            : "Ingelogd met DigiD")
            );
        }
    }

    private static class BetalingenListView extends ListView<ListBetalingDto> {

        BetalingenListView(String id, List<ListBetalingDto> betalingen) {
            super(id, betalingen);
        }

        @Override
        protected void populateItem(ListItem<ListBetalingDto> item) {
            ListBetalingDto betaling = item.getModelObject();
            item.add(
                    new Label("gestartOp", datumTijd(betaling.gestartOp())),
                    new Label("waarvoor", betaling.waarvoor()),
                    new Label("bedrag", prijs(betaling.bedrag())),
                    new Label("status", BetalingAdministrationPage.statusLabel(betaling.status())),
                    new Label("afgerondOp", datumTijd(betaling.afgerondOp())),
                    new Label("betaler", betaling.betalerBsn().getValue()),
                    new Label("kenmerk", betaling.betalingskenmerk())
            );
        }
    }

    private class BetaalmutatiesListView extends ListView<ListBetaalmutatieDto> {

        BetaalmutatiesListView(String id, List<ListBetaalmutatieDto> betaalmutaties) {
            super(id, betaalmutaties);
        }

        @Override
        protected void populateItem(ListItem<ListBetaalmutatieDto> item) {
            ListBetaalmutatieDto mutatie = item.getModelObject();

            Form<Void> verwijderForm = new Form<>("verwijderForm");
            RdButton verwijderen = new RdButton("verwijderen", Model.of("Verwijderen")) {
                @Override
                public void onSubmit() {
                    try {
                        dossierAdministrationService.deleteBetaalmutatie(dossierId, mutatie.id());
                        naarDetailPagina(DossierTab.KOSTEN);
                    } catch (BetaalmutatieNietMogelijkException e) {
                        error(e.getMessage());
                    }
                }
            };
            verwijderen.setAppearance(RdButtonAppearance.SECONDARY_ACTION);
            verwijderForm.add(verwijderen);
            verwijderForm.setVisible(mutatie.verwijderbaar());

            item.add(
                    new Label("omschrijving", mutatie.omschrijving()),
                    new Label("bedrag", prijs(mutatie.bedrag())),
                    new Label("status", mutatie.betaald() ? "Betaald" : "Te betalen"),
                    new Label("aangemaakt", mutatie.aangemaaktDoor() + ", " + datumTijd(mutatie.aangemaaktOp())
                            + (mutatie.prijswijziging() ? " (prijswijziging)" : "")),
                    verwijderForm
            );
        }
    }

    private class BestandenListView extends ListView<ListDossierBestandDto> {

        BestandenListView(String id, List<ListDossierBestandDto> bestanden) {
            super(id, bestanden);
        }

        @Override
        protected void populateItem(ListItem<ListDossierBestandDto> item) {
            ListDossierBestandDto bestand = item.getModelObject();
            ResourceLink<Void> download = new ResourceLink<>("download", new BestandResource(bestand.id()));
            download.add(new Label("bestandsnaam", bestand.bestandsnaam()));

            Form<Void> verwijderForm = new Form<>("verwijderForm");
            RdButton verwijderen = new RdButton("verwijderen", Model.of("Verwijderen")) {
                @Override
                public void onSubmit() {
                    dossierAdministrationService.deleteBestand(dossierId, bestand.id());
                    naarDetailPagina(DossierTab.BESTANDEN);
                }
            };
            verwijderen.setAppearance(RdButtonAppearance.SECONDARY_ACTION);
            verwijderForm.add(verwijderen);

            item.add(
                    download,
                    new Label("bijlageType", bestand.bijlageType().getLabel()),
                    new Label("opmerking", bestand.opmerking() != null ? bestand.opmerking().getValue() : "-"),
                    new Label("grootte", Bytes.bytes(bestand.grootte()).toString(NEDERLAND)),
                    new Label("toegevoegd", bestand.toegevoegdDoor() + ", " + datumTijd(bestand.toegevoegdOp())),
                    verwijderForm
            );
        }
    }

    /**
     * Levert de inhoud van een bestand pas bij het downloaden, zodat de inhoud niet in de pagina (en de
     * Wicket-sessie) terechtkomt, en elke download in het inzagelog komt.
     */
    private class BestandResource extends AbstractResource {

        private final long bestandId;

        BestandResource(long bestandId) {
            this.bestandId = bestandId;
        }

        @Override
        protected ResourceResponse newResourceResponse(Attributes attributes) {
            DossierBestandDto bestand = dossierAdministrationService.findBestand(dossierId, bestandId);
            ResourceResponse response = new ResourceResponse();
            response.setContentType(bestand.bestandType().getContentType());
            response.setFileName(bestand.bestandsnaam());
            response.setContentDisposition(ContentDisposition.ATTACHMENT);
            response.setContentLength(bestand.inhoud().length);
            response.disableCaching();
            response.setWriteCallback(new WriteCallback() {
                @Override
                public void writeData(Attributes attributes) {
                    attributes.getResponse().write(bestand.inhoud());
                }
            });
            return response;
        }
    }

    private class BestandToevoegenDialog extends RdDialogBorder {

        BestandToevoegenDialog(String id) {
            super(id, Model.of("Bijlage toevoegen"), () -> RotterdamIconBehavior.CLOSE,
                    RdDialogHeadingLevel.LEVEL_2);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            // Sluiten mag het formulier niet valideren of verwerken.
            ((IFormSubmittingComponent) getCloseButtonComponent()).setDefaultFormProcessing(false);
        }

        @Override
        protected Component newFooterContent(String id) {
            return new WebMarkupContainer(id);
        }

        @Override
        protected void onClose(AjaxRequestTarget target) {
            close(target);
        }
    }

    private class BestandToevoegenForm extends Form<BijlageFormDto> {

        private final BestandToevoegenDialog dialog = new BestandToevoegenDialog("bijlageDialog");
        private RdFormFieldFileUpload bestand;

        BestandToevoegenForm(String id) {
            super(id, Model.of(new BijlageFormDto()));
            setMultiPart(true);
            setMaxSize(Bytes.bytes(DossierBestandType.MAX_GROOTTE + 1024 * 1024));
            setFileMaxSize(Bytes.bytes(DossierBestandType.MAX_GROOTTE));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            IModel<BijlageFormDto> model = getModel();
            String extensies = DossierBestandType.alleExtensies().stream()
                    .map(extensie -> "." + extensie)
                    .collect(Collectors.joining(","));
            bestand = new RdFormFieldFileUpload("bestand",
                    LambdaModel.of(model, BijlageFormDto::getBestanden, BijlageFormDto::setBestanden),
                    Model.of("Bestand"))
                    .withInput(input -> input.add(AttributeModifier.replace("accept", extensies)));
            add(dialog.add(
                    new FeedbackPanel("formFeedback", new ContainerFeedbackMessageFilter(this)),
                    bestand,
                    new RdFormFieldSelect<>("bijlageType",
                            LambdaModel.of(model, BijlageFormDto::getBijlageType, BijlageFormDto::setBijlageType),
                            Model.of("Type bijlage"),
                            List.of(DossierBijlageType.values()),
                            new LambdaChoiceRenderer<>(DossierBijlageType::getLabel, DossierBijlageType::name))
                            .setRequired(true),
                    new RdFormFieldTextInput<>("opmerking",
                            LambdaModel.of(model, BijlageFormDto::getOpmerking, BijlageFormDto::setOpmerking),
                            Model.of("Opmerking"))
                            .setModelType(BijlageOpmerking.class)
                            .withTextInput((input, field) ->
                                    input.add(AttributeModifier.replace("maxlength", BijlageOpmerking.MAX_LENGTE))),
                    new Label("toegestaan", "Documenten en afbeeldingen ("
                            + String.join(", ", DossierBestandType.alleExtensies()) + "), maximaal "
                            + DossierBestandType.MAX_GROOTTE / (1024 * 1024) + " MB."),
                    new RdAjaxButton("toevoegen", Model.of("Toevoegen")) {
                        @Override
                        protected void onAfterSubmit(AjaxRequestTarget target) {
                            if (BestandToevoegenForm.this.hasErrorMessage()) {
                                toonOpnieuw(target);
                            }
                        }

                        @Override
                        protected void onError(AjaxRequestTarget target) {
                            toonOpnieuw(target);
                        }
                    }
            ));
        }

        @Override
        protected void onSubmit() {
            FileUpload upload = bestand.getFileUpload();
            if (upload == null) {
                error("Kies een bestand.");
                return;
            }
            BijlageFormDto formDto = getModelObject();
            try {
                dossierAdministrationService.createBestand(dossierId, new CreateDossierBestandDto(
                        upload.getClientFileName(), formDto.getBijlageType(), formDto.getOpmerking(),
                        upload.getBytes()));
                naarDetailPagina(DossierTab.BESTANDEN);
            } catch (BestandNietToegestaanException e) {
                error(e.getMessage());
            }
        }

        void open(AjaxRequestTarget target) {
            dialog.showModal(target);
        }

        /** Toont het formulier met de foutmeldingen opnieuw in de geopende dialog. */
        private void toonOpnieuw(AjaxRequestTarget target) {
            target.add(this);
            dialog.showModal(target);
        }
    }

    private static String tekst(String waarde) {
        return waarde != null && !waarde.isBlank() ? waarde : "-";
    }

    private static String datum(LocalDate datum) {
        return datum != null ? datum.format(DATUM) : "-";
    }

    static String datumTijd(LocalDateTime datumTijd) {
        return datumTijd != null ? datumTijd.format(DATUM_TIJD) : "-";
    }

    static String prijs(Bedrag prijs) {
        return prijs != null ? "€ " + prijs.format() : "-";
    }
}
