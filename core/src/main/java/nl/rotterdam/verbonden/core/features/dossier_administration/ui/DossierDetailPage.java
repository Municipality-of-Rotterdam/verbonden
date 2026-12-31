package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import nl.rotterdam.nl_design_system.rotterdam_extensions.wicket.components.rotterdam_icon.RotterdamIconBehavior;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlert;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlertType;
import nl.rotterdam.nl_design_system.wicket.components.button.RdAjaxButton;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButtonAppearance;
import nl.rotterdam.nl_design_system.wicket.components.dialog.RdDialogBorder;
import nl.rotterdam.nl_design_system.wicket.components.dialog.RdDialogHeadingLevel;
import nl.rotterdam.nl_design_system.wicket.components.form_field_checkbox.RdFormFieldCheckbox;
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
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.IndienenZonderBetalingNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBijlageType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierWorkflowService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.WorkflowDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.WorkflowHistorieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietCompleetException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.OntbrekendOnderdeel;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingLooptAlException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SidebarExtraItemDto;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.VrijeTrouwlocatieDto;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.Component;
import org.apache.wicket.ajax.AjaxEventBehavior;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.feedback.ContainerFeedbackMessageFilter;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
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
import org.apache.wicket.model.StringResourceModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.request.resource.AbstractResource;
import org.apache.wicket.request.resource.ContentDisposition;
import org.apache.wicket.util.lang.Bytes;
import org.apache.wicket.spring.injection.annot.SpringBean;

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

    @SpringBean
    private DossierWorkflowService workflowService;
    @SpringBean
    private CurrentUserProvider currentUserProvider;

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter DATUM_TIJD = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    private static final Locale NEDERLAND = Locale.of("nl", "NL");
    private final IModel<WorkflowDto> workflow = LoadableDetachableModel.of(() -> workflowService.findWorkflow(dossierId));

    /** De tab die bij het openen van de pagina gekozen was; acties in de samenvatting keren daarnaar terug. */
    private final DossierTab gekozenTab;

    public DossierDetailPage(PageParameters params) {
        super(params);
        gekozenTab = DossierTab.vanParameterwaarde(params.get(TAB).toOptionalString());

        List<DossierTabbedPanel.Tab> tabs = Arrays.stream(DossierTab.values())
                .<DossierTabbedPanel.Tab>map(TabInhoud::new)
                .toList();

        pageBody.add(
                new Label("titel", "Dossier " + dossier.dossiernummer()),
                new BookmarkablePageLink<>("terugLink", DossierAdministrationPage.class),
                new ResourceLink<>("jsonLink", new DossierJsonResourceReference(), parametersVoor(dossierId)),
                new FeedbackPanel("feedback"),

                new Label("status", dossier.status().getLabel()),
                new Label("kanaal", dossier.kanaal().getLabel()),
                new Label("aangemaaktOp", datumTijd(dossier.aangemaaktOp())),
                new Label("aangemaaktDoor", "door " + dossier.aangemaaktDoor()).setVisible(dossier.aangemaaktDoor() != null),
                new Label("ingediendOp", datumTijd(dossier.ingediendOp())),
                new WebMarkupContainer("nietCompleet")
                        .add(new OntbrekendeOnderdelenListView("ontbrekendeOnderdelen", dossier.ontbrekendeOnderdelen()))
                        .setVisible(dossier.status() == DossierStatus.CONCEPT && !dossier.compleet()),
                new RdAlert("tijdslotVervallen", new ResourceModel("dossier.tijdslot.vervallen"), RdAlertType.WARNING)
                        .setVisible(dossier.status() == DossierStatus.CONCEPT
                                && dossierAdministrationService.isTijdslotVervallen(dossierId)),
                new RdAlert("betalingNodig",
                        Model.of("Er moet nog een betaling worden verwerkt. Zodra de betaling is gelukt, "
                                + "wordt het dossier direct ingediend."),
                        RdAlertType.INFO)
                        .setVisible(isCompleetConcept() && kostGeld() && !isImport()),
                new RdAlert("importGeldtAlsBetaald", new StringResourceModel("dossier.import.geldt.als.betaald", this)
                        .setParameters(prijs(dossier.totaalPrijs())), RdAlertType.INFO)
                        .setVisible(isCompleetConcept() && kostGeld() && isImport()),
                new ActiesForm("actiesForm"),
                new Label("behandelaar", workflow.map(dto -> tekst(dto.behandelaar()))),
                new WorkflowForm("workflowForm"),
                new ListView<>("workflowHistorie", workflow.map(dto -> dto.historie().reversed())) {
                    @Override
                    protected void populateItem(ListItem<WorkflowHistorieDto> item) {
                        WorkflowHistorieDto regel = item.getModelObject();
                        item.add(new Label("status", regel.status().getLabel()),
                                new Label("medewerker", tekst(regel.medewerker())),
                                new Label("gewijzigdOp", datumTijd(regel.gewijzigdOp())),
                                new Label("behandelaar", tekst(regel.behandelaar())));
                    }
                },

                new DossierTabbedPanel("tabs", dossierId, tabs, gekozenTab)
        );
    }

    private class WorkflowForm extends Form<Void> {
        WorkflowForm(String id) {
            super(id);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(new WorkflowToewijzingPanel("toewijzing", Model.ofList(List.of(dossierId)),
                            workflow.map(dto -> WorkflowActies.magToegewezenWorden(dto.status()))) {
                        @Override
                        protected void naToewijzen() {
                            naarDetailPagina(gekozenTab);
                        }
                    },
                    new ListView<>("statusActies", workflow.map(dto -> WorkflowActies.vervolgstatussen(dto.status()))) {
                        @Override
                        protected void populateItem(ListItem<DossierStatus> item) {
                            DossierStatus doel = item.getModelObject();
                            RdButton statusWijzigen = new RdButton("statusWijzigen",
                                    new ResourceModel("dossier.workflow.status.actie." + doel.name())) {
                                @Override
                                protected void onConfigure() {
                                    super.onConfigure();
                                    WorkflowDto actueel = workflow.getObject();
                                    setVisible(WorkflowActies.magStatusWijzigen(currentUserProvider.getCurrentUser(),
                                            actueel.behandelaar())
                                            && WorkflowActies.vervolgstatussen(actueel.status()).contains(doel));
                                }

                                @Override
                                public void onSubmit() {
                                    try {
                                        if (doel == DossierStatus.GEANNULEERD) {
                                            dossierAdministrationService.annuleer(dossierId);
                                            // Het paar krijgt geen bericht; de medewerker moet dat zelf doen
                                            getSession().warn(getString("dossier.workflow.annuleren.waarschuwing"));
                                        } else {
                                            workflowService.wijzigStatus(dossierId, doel);
                                        }
                                        naarDetailPagina(gekozenTab);
                                    } catch (IllegalArgumentException | IllegalStateException e) {
                                        error("Status wijzigen is niet gelukt: " + e.getMessage());
                                    } catch (AccessDeniedException e) {
                                        error("U heeft geen rechten voor deze actie.");
                                    } catch (OptimisticLockingFailureException e) {
                                        error("Het dossier is intussen door iemand anders gewijzigd. Ververs de pagina en probeer het opnieuw.");
                                    }
                                }
                            };
                            if (doel == DossierStatus.GEANNULEERD) {
                                statusWijzigen.add(new BevestigingBehavior(
                                        new ResourceModel("dossier.workflow.annuleren.bevestigen")));
                            }
                            item.add(statusWijzigen);
                        }
                    });
        }
    }

    /** De inhoud van een tab, als fragment uit de markup van deze pagina. */
    private class TabInhoud extends DossierTabbedPanel.Tab {

        TabInhoud(DossierTab dossierTab) {
            super(dossierTab);
        }

        @Override
        public WebMarkupContainer getPanel(String panelId) {
            return switch (getDossierTab()) {
                case CEREMONIE -> new CeremonieFragment(panelId);
                case PARTNERS -> new PartnersFragment(panelId);
                case GETUIGEN -> new GetuigenFragment(panelId);
                case KOSTEN -> new KostenFragment(panelId);
                case BESTANDEN -> new BestandenFragment(panelId);
                case COMMUNICATIE -> new CommunicatieFragment(panelId);
                case NOTITIES -> new NotitiesFragment(panelId);
            };
        }
    }

    private class CeremonieFragment extends Fragment {

        CeremonieFragment(String id) {
            super(id, "ceremonieTab", DossierDetailPage.this);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            PageParameters dossierParams = parametersVoor(dossierId);
            add(
                    new BookmarkablePageLink<>("ceremonieWijzigen", DossierCeremonieUpdatePage.class, dossierParams),
                    new Label("registratieType", dossier.registratieType().getLabel()),
                    new Label("ceremonieSoort", dossier.ceremonieSoort().getLabel()),
                    new Label("taal", dossier.taal() != null ? dossier.taal().getLabel() : "Nog niet gekozen"),
                    new Label("aantalBezoekers", dossier.aantalBezoekers() != null
                            ? String.valueOf(dossier.aantalBezoekers()) : "Nog niet ingevuld"),
                    new Label("locatiePrijs", prijs(dossier.locatiePrijs())),
                    new Label("locatie", tekst(dossier.locatieNaam())),
                    vrijeLocatieDetails(),

                    new BookmarkablePageLink<>("afspraakWijzigen", DossierAfspraakUpdatePage.class, dossierParams),
                    new Label("datumTijdHuwelijk", dossier.datumTijdHuwelijk() != null
                            ? datumTijd(dossier.datumTijdHuwelijk()) : "Nog niet gekozen")
            );
        }
    }

    private class PartnersFragment extends Fragment {

        PartnersFragment(String id) {
            super(id, "partnersTab", DossierDetailPage.this);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(
                    new PartnersListView("partners", dossier.partners(), dossier.kanaal()),
                    new Label("partner2NietGekoppeld", "Partner 2 is nog niet aan het dossier gekoppeld.")
                            .setVisible(dossier.partners().size() < 2),
                    new BookmarkablePageLink<>("partnerToevoegen", DossierPartnerCreatePage.class,
                            parametersVoor(dossierId))
                            .setVisible(DossierPartnerCreatePage.kanPartnerToevoegen(dossier))
            );
        }
    }

    private class GetuigenFragment extends Fragment {

        GetuigenFragment(String id) {
            super(id, "getuigenTab", DossierDetailPage.this);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(
                    new BookmarkablePageLink<>("getuigenWijzigen", DossierGetuigenUpdatePage.class,
                            parametersVoor(dossierId)),
                    new Label("getuigenAantal", dossier.getuigen().stream().filter(g -> g.naam() != null).count()
                            + " ingevuld, " + DossierGetuigenUpdatePage.aantalGetuigenTekst(dossier.ceremonieSoort())
                            + " nodig"),
                    new GetuigenListView("getuigen", dossier.getuigen())
            );
        }
    }

    private class KostenFragment extends Fragment {

        KostenFragment(String id) {
            super(id, "kostenTab", DossierDetailPage.this);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(
                    new BookmarkablePageLink<>("extrasWijzigen", DossierExtrasUpdatePage.class,
                            parametersVoor(dossierId)),
                    new ExtrasListView("extras", dossier.extras()),
                    new Label("geenExtras", "Geen extra's gekozen").setVisible(dossier.extras().isEmpty()),
                    new Label("totaalPrijs", prijs(dossier.totaalMetBetaalmutaties())),
                    new Label("totaalVerdeling", new StringResourceModel("dossier.kosten.totaal.verdeling",
                            DossierDetailPage.this).setParameters(prijs(dossier.totaalPrijs()),
                            prijs(dossier.handmatigeBetaalmutaties())))
                            .setVisible(dossier.handmatigeBetaalmutaties().isPositive()),

                    new RdAlert("teVeelBetaald", new StringResourceModel("dossier.kosten.te.veel.betaald",
                            DossierDetailPage.this).setParameters(prijs(dossier.teVeelBetaald())),
                            RdAlertType.WARNING).setVisible(dossier.teVeelBetaald() != null),
                    // Zonder afspraak telt het tarief van het tijdslot niet mee: of er te veel betaald is, staat dan
                    // nog niet vast
                    new RdAlert("prijsNietVast", new ResourceModel("dossier.kosten.zonder.afspraak"),
                            RdAlertType.INFO).setVisible(dossier.status().isBetaalmutatieMogelijk()
                            && dossier.datumTijdHuwelijk() == null),
                    new BookmarkablePageLink<>("baliebetalingVastleggen", BaliebetalingCreatePage.class,
                            parametersVoor(dossierId))
                            .setVisible(dossier.status() == DossierStatus.CONCEPT && dossier.compleet() && kostGeld()),
                    new BetalingenListView("betalingen", dossier.betalingen()),
                    new Label("geenBetalingen", "Er zijn nog geen betalingen.")
                            .setVisible(dossier.betalingen().isEmpty()),

                    new BookmarkablePageLink<>("betaalmutatieToevoegen", BetaalmutatieCreatePage.class,
                            parametersVoor(dossierId))
                            .setVisible(dossier.betaalmutatieToevoegenMogelijk()),
                    new BetaalmutatiesListView("betaalmutaties", dossier.betaalmutaties()),
                    new Label("geenBetaalmutaties", "Er zijn geen betaalmutaties.")
                            .setVisible(dossier.betaalmutaties().isEmpty())
            );
        }
    }

    private class BestandenFragment extends Fragment {

        BestandenFragment(String id) {
            super(id, "bestandenTab", DossierDetailPage.this);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            BestandToevoegenForm bestandToevoegenForm = new BestandToevoegenForm("bestandToevoegenForm");
            add(
                    new BestandenListView("bestanden", dossier.bestanden()),
                    new Label("geenBestanden", "Er zijn nog geen bestanden toegevoegd.")
                            .setVisible(dossier.bestanden().isEmpty()),
                    new WebMarkupContainer("bijlageToevoegen").add(new AjaxEventBehavior("click") {
                        @Override
                        protected void onEvent(AjaxRequestTarget target) {
                            bestandToevoegenForm.open(target);
                        }
                    }),
                    bestandToevoegenForm
            );
        }
    }

    private class CommunicatieFragment extends Fragment {

        CommunicatieFragment(String id) {
            super(id, "communicatieTab", DossierDetailPage.this);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            List<ListDossierMailDto> mails = dossierAdministrationService.findMails(dossierId);
            add(
                    new BookmarkablePageLink<>("mailOpstellen", DossierMailCreatePage.class, parametersVoor(dossierId))
                            .setVisible(magOpenen(DossierMailCreatePage.class)),
                    new MailsListView("mails", mails),
                    new Label("geenMails", "Er zijn nog geen e-mails verstuurd.").setVisible(mails.isEmpty())
            );
        }
    }

    private class NotitiesFragment extends Fragment {

        NotitiesFragment(String id) {
            super(id, "notitiesTab", DossierDetailPage.this);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            List<ListDossierNotitieDto> notities = dossierAdministrationService.findNotities(dossierId);
            add(
                    new NotitiesListView("notities", notities),
                    new Label("geenNotities", "Er zijn nog geen notities toegevoegd.").setVisible(notities.isEmpty()),
                    new NotitieToevoegenForm("notitieToevoegenForm")
            );
        }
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
            naarDetailPagina(DossierTab.CEREMONIE);
        }
    }

    private static class GetuigenListView extends ListView<DetailGetuigeDto> {

        GetuigenListView(String id, List<DetailGetuigeDto> getuigen) {
            super(id, getuigen);
        }

        @Override
        protected void populateItem(ListItem<DetailGetuigeDto> item) {
            DetailGetuigeDto getuige = item.getModelObject();
            item.add(
                    new Label("titel", "Getuige " + getuige.volgnummer()),
                    new Label("naam", tekst(getuige.naam())),
                    new Label("voornamen", tekst(getuige.voornamen())),
                    new Label("achternaam", tekst(getuige.achternaam())),
                    new Label("geboortedatum", datum(getuige.geboortedatum())),
                    new Label("postcode", getuige.postcode() != null ? getuige.postcode().getValue() : "-"),
                    new Label("woonplaats", tekst(getuige.woonplaats())),
                    new Label("land", tekst(getuige.land())),
                    new Label("bsn", getuige.bsn() != null ? getuige.bsn().getValue() : "-")
            );
        }
    }

    private static class ExtrasListView extends ListView<SidebarExtraItemDto> {

        ExtrasListView(String id, List<SidebarExtraItemDto> extras) {
            super(id, extras);
        }

        @Override
        protected void populateItem(ListItem<SidebarExtraItemDto> item) {
            SidebarExtraItemDto extra = item.getModelObject();
            item.add(
                    new Label("naam", extra.naam()),
                    new Label("prijs", extra.prijs() != null ? prijs(extra.prijs()) : "")
            );
        }
    }

    /** Wat nog ingevuld moet worden, elk met een link naar de plek waar de medewerker het kan invullen. */
    private class OntbrekendeOnderdelenListView extends ListView<OntbrekendOnderdeel> {

        OntbrekendeOnderdelenListView(String id, List<OntbrekendOnderdeel> onderdelen) {
            super(id, onderdelen);
        }

        @Override
        protected void populateItem(ListItem<OntbrekendOnderdeel> item) {
            OntbrekendOnderdeel onderdeel = item.getModelObject();
            item.add(linkNaarInvullen(onderdeel).add(new Label("label", omschrijving(onderdeel))));
        }

        private BookmarkablePageLink<Void> linkNaarInvullen(OntbrekendOnderdeel onderdeel) {
            return switch (onderdeel) {
                case TAAL, LOCATIE, AANTAL_BEZOEKERS ->
                        new BookmarkablePageLink<>("link", DossierCeremonieUpdatePage.class, parametersVoor(dossierId));
                case DATUM ->
                        new BookmarkablePageLink<>("link", DossierAfspraakUpdatePage.class, parametersVoor(dossierId));
                case GETUIGEN ->
                        new BookmarkablePageLink<>("link", DossierGetuigenUpdatePage.class, parametersVoor(dossierId));
                case PARTNER_GEKOPPELD, ACHTERNAMEN, IDENTITEIT ->
                        new BookmarkablePageLink<>("link", DossierDetailPage.class, parametersVoor(dossierId, DossierTab.PARTNERS));
            };
        }

        private String omschrijving(OntbrekendOnderdeel onderdeel) {
            return switch (onderdeel) {
                case TAAL -> "De taal van de ceremonie is nog niet gekozen.";
                case DATUM -> "De datum en tijd zijn nog niet gekozen.";
                case LOCATIE -> "De trouwlocatie is nog niet gekozen.";
                case PARTNER_GEKOPPELD -> "Partner 2 is nog niet aan het dossier gekoppeld.";
                case ACHTERNAMEN -> "Nog niet beide partners hebben hun achternaam gekozen.";
                case IDENTITEIT -> DossierDetailPage.this.getString("dossier.ontbrekend.identiteit");
                case GETUIGEN -> "De gegevens van de getuigen zijn nog niet compleet.";
                case AANTAL_BEZOEKERS -> "Het aantal bezoekers is nog niet ingevuld.";
            };
        }
    }

    private class NotitiesListView extends ListView<ListDossierNotitieDto> {

        NotitiesListView(String id, List<ListDossierNotitieDto> notities) {
            super(id, notities);
        }

        @Override
        protected void populateItem(ListItem<ListDossierNotitieDto> item) {
            ListDossierNotitieDto notitie = item.getModelObject();
            item.add(
                    new Label("auteur", notitie.gebruikersnaam()),
                    new Label("aangemaakt", datumTijd(notitie.aangemaaktOp())),
                    new Label("tekst", notitie.tekst())
            );
        }
    }

    private class NotitieToevoegenForm extends Form<DossierNotitieFormDto> {

        NotitieToevoegenForm(String id) {
            super(id, Model.of(new DossierNotitieFormDto()));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(
                    new RdFormFieldTextArea<>("notitie",
                            LambdaModel.of(getModel(), DossierNotitieFormDto::getTekst,
                                    DossierNotitieFormDto::setTekst),
                            Model.of("Notitie"),
                            Model.of(String.format(NEDERLAND, "Maximaal %,d tekens.", CreateDossierNotitieDto.MAX_LENGTE)))
                            .setRequired(true)
                            .withTextArea((textArea, formField) -> textArea.add(
                                    AttributeModifier.replace("maxlength", CreateDossierNotitieDto.MAX_LENGTE),
                                    AttributeModifier.replace("rows", 8))),
                    new RdButton("toevoegen", Model.of("Notitie toevoegen"))
            );
        }

        @Override
        protected void onSubmit() {
            try {
                dossierAdministrationService.createNotitie(dossierId,
                        new CreateDossierNotitieDto(getModelObject().getTekst()));
                naarDetailPagina(DossierTab.NOTITIES);
            } catch (IllegalArgumentException e) {
                error(e.getMessage());
            }
        }
    }

    private class MailsListView extends ListView<ListDossierMailDto> {

        MailsListView(String id, List<ListDossierMailDto> mails) {
            super(id, mails);
        }

        @Override
        protected void populateItem(ListItem<ListDossierMailDto> item) {
            ListDossierMailDto mail = item.getModelObject();
            item.add(
                    new BookmarkablePageLink<>("bekijken", DossierMailDetailPage.class,
                            DossierMailDetailPage.parametersVoor(dossierId, mail.id()))
                            .add(new Label("onderwerp", mail.onderwerp())),
                    new Label("ontvanger", mail.ontvanger() != null ? mail.ontvanger() : "-"),
                    new Label("aangemaakt", datumTijd(mail.aangemaaktOp())),
                    new Label("status", mail.status().getLabel()),
                    new Label("pogingen", mail.aantalPogingen()),
                    new Label("laatstePoging", mail.laatstePogingOp() != null ? datumTijd(mail.laatstePogingOp()) : "-"),
                    new Label("volgendePoging", mail.volgendePogingOp() != null ? datumTijd(mail.volgendePogingOp()) : "-")
            );
        }
    }

    /**
     * Indienen van een compleet concept. Een geïmporteerd concept kan ook zonder betaling, en zonder e-mail aan het
     * paar.
     */
    private class ActiesForm extends Form<Void> {

        private final IModel<Boolean> zonderMails = Model.of(false);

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
                        if (isImport()) {
                            dossierAdministrationService.dienImportIn(dossierId, !zonderMails.getObject());
                        } else {
                            dossierAdministrationService.dienIn(dossierId);
                        }
                        naarDetailPagina(gekozenTab);
                    } catch (DossierNietCompleetException e) {
                        error("Het dossier is nog niet compleet.");
                    } catch (IndienenZonderBetalingNietMogelijkException e) {
                        error(e.getMessage());
                    } catch (BetalingLooptAlException e) {
                        error(DossierDetailPage.this.getString("dossier.beheer.betaling.loopt"));
                    } catch (AccessDeniedException e) {
                        error("U heeft geen rechten voor deze actie.");
                    } catch (OptimisticLockingFailureException e) {
                        error("Het dossier is intussen door iemand anders gewijzigd. Ververs de pagina en probeer het opnieuw.");
                    }
                }
            };
            indienen.setAppearance(RdButtonAppearance.PRIMARY_ACTION);
            // Kost het dossier geld, dan dient het in via de betaling (online of aan de balie). Een geïmporteerd
            // dossier geldt als betaald.
            indienen.setVisible(isCompleetConcept() && (!kostGeld() || isImport()));

            add(
                    new RdFormFieldCheckbox("zonderMails", zonderMails,
                            new ResourceModel("dossier.import.indienen.zonder.mails"),
                            new ResourceModel("dossier.import.indienen.zonder.mails.uitleg"))
                            .setVisible(isCompleetConcept() && isImport()),
                    indienen
            );
        }
    }

    private class PartnersListView extends ListView<DetailPartnerDto> {

        private final AanmaakKanaal kanaal;

        PartnersListView(String id, List<DetailPartnerDto> partners, AanmaakKanaal kanaal) {
            super(id, partners);
            this.kanaal = kanaal;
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
                    new Label("identiteit", identiteit(partner))
            );
        }

        /**
         * Hoe de identiteit van de partner vaststaat. Een medewerker legt een controle aan de balie of in een
         * videogesprek vast; een online aanvraag is met DigiD gedaan. Bij een geïmporteerd dossier gebeurde dat in
         * het andere systeem en is hier niets van bekend.
         */
        private String identiteit(DetailPartnerDto partner) {
            if (partner.identiteitNogControleren()) {
                return DossierDetailPage.this.getString("dossier.partner.identiteit.nog.controleren");
            }
            if (partner.identiteitGecontroleerdDoor() != null) {
                return "Gecontroleerd door " + partner.identiteitGecontroleerdDoor()
                        + " op " + datumTijd(partner.identiteitGecontroleerdOp());
            }
            return kanaal == AanmaakKanaal.IMPORT ? "Vastgesteld in het andere systeem" : "Ingelogd met DigiD";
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
                    new Label("betaler", betaling.betaaldDoor()),
                    new Label("kenmerk", betaling.betalingskenmerk() != null ? betaling.betalingskenmerk() : "-")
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
                    new Label("status", status(mutatie)),
                    new Label("aangemaakt", mutatie.aangemaaktDoor() + ", " + datumTijd(mutatie.aangemaaktOp())
                            + (mutatie.prijswijziging() ? " (prijswijziging)" : "")),
                    new BookmarkablePageLink<>("aanDeBalieBetaald", BaliebetalingCreatePage.class,
                            BaliebetalingCreatePage.parametersVoorMutatie(dossierId, mutatie.id()))
                            .setVisible(mutatie.teBetalen().isPositive()
                                    && dossier.status().isBetaalmutatieMogelijk()),
                    verwijderForm
            );
        }

        /** Betaald, te betalen, of (deels) verrekend met wat het paar te veel heeft betaald. */
        private IModel<String> status(ListBetaalmutatieDto mutatie) {
            if (mutatie.betaald()) {
                return new ResourceModel("dossier.betaalmutatie.status.betaald");
            }
            if (!mutatie.verrekend().isPositive()) {
                return new ResourceModel("dossier.betaalmutatie.status.te.betalen");
            }
            if (!mutatie.teBetalen().isPositive()) {
                return new ResourceModel("dossier.betaalmutatie.status.verrekend");
            }
            return new StringResourceModel("dossier.betaalmutatie.status.deels.verrekend", DossierDetailPage.this)
                    .setParameters(prijs(mutatie.teBetalen()), prijs(mutatie.verrekend()));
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
                    try {
                        dossierAdministrationService.deleteBestand(dossierId, bestand.id());
                        naarDetailPagina(DossierTab.BESTANDEN);
                    } catch (BestandNietToegestaanException e) {
                        error(e.getMessage());
                    }
                }
            };
            verwijderen.setAppearance(RdButtonAppearance.SECONDARY_ACTION);
            verwijderForm.add(verwijderen);
            // Een betaalbewijs hoort bij een betaling aan de balie en blijft bewaard
            verwijderForm.setVisible(bestand.bijlageType() != DossierBijlageType.BETAALBEWIJS);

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
                            Arrays.stream(DossierBijlageType.values())
                                    .filter(type -> type != DossierBijlageType.BETAALBEWIJS)
                                    .toList(),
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

    private boolean isCompleetConcept() {
        return dossier.status() == DossierStatus.CONCEPT && dossier.compleet();
    }

    private boolean isImport() {
        return dossier.kanaal() == AanmaakKanaal.IMPORT;
    }

    /** Of het paar voor het dossier moet betalen. */
    private boolean kostGeld() {
        return dossier.totaalMetBetaalmutaties() != null && dossier.totaalMetBetaalmutaties().isPositive();
    }

    static String prijs(Bedrag prijs) {
        return prijs != null ? "€ " + prijs.format() : "-";
    }
}
