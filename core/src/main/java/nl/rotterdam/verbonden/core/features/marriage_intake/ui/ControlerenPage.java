package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.OnlineBetalenService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BedragGewijzigdException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingLooptAlException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStartResultaat;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietCompleetException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietWijzigbaarException;
import nl.rotterdam.verbonden.core.online_betalen.OnlineBetalenNietBeschikbaarException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.GetuigeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.OntbrekendOnderdeel;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SidebarExtraItemDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TijdslotNietBeschikbaarException;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlert;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlertType;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.link.Link;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.request.flow.RedirectToUrlException;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.wicketstuff.minis.behavior.EnabledModelBehavior;
import org.wicketstuff.minis.behavior.VisibleModelBehavior;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;

public class ControlerenPage extends IntakeBasePage {

    private static final DateTimeFormatter DATUM_FORMAT =
            DateTimeFormatter.ofPattern("d MMMM yyyy 'om' HH:mm", Locale.forLanguageTag("nl-NL"));

    private static final Logger LOG = LoggerFactory.getLogger(ControlerenPage.class);

    @SpringBean
    private MarriageIntakeService marriageIntakeService;

    @SpringBean
    private OnlineBetalenService onlineBetalenService;

    private final IModel<DossierSamenvattingDto> dossierModel =
            LoadableDetachableModel.of(() -> marriageIntakeService.findByDossierId(dossierId));
    private IModel<List<PartnerGegevensDto>> partnerGegevensModel;
    private IModel<List<GetuigeDto>> getuigenModel;
    // Eenmalige melding: wordt na het renderen gewist, zodat hij na een refresh niet opnieuw verschijnt
    private boolean betalingMislukt;
    // Eenmalige melding, net als hierboven
    private boolean bedragGewijzigd;
    /** Het totaalbedrag zoals de burger het op deze pagina ziet; alleen daarmee mag de betaling starten. */
    private Bedrag getoondBedrag;

    /**
     * De controleerpagina met een melding dat de betaling niet is gelukt.
     */
    static ControlerenPage naMislukteBetaling(UUID dossierId) {
        ControlerenPage page = new ControlerenPage();
        page.getPageParameters().mergeWith(makeDossierPageParameters(dossierId));
        page.betalingMislukt = true;
        return page;
    }

    @Override
    protected IntakeStep getActiveStep() {
        return IntakeStep.CONTROLEREN;
    }

    @Override
    protected boolean hasIntakeContentBorder() {
        return false;
    }

    @Override
    protected IModel<String> getTitleModel() {
        return new ResourceModel("intake.page.title.controleren");
    }

    @Override
    protected IModel<String> getStepHeadingModel() {
        return new ResourceModel("controleren.heading");
    }

    @Override
    protected IModel<String> getStepIntroModel() {
        return new ResourceModel("controleren.intro");
    }

    @Override
    protected IModel<DossierSamenvattingDto> getSidebarDossierModel() {
        return dossierModel;
    }

    @Override
    protected IModel<List<PartnerGegevensDto>> getSidebarPartnerGegevensModel() {
        return partnerGegevensModel();
    }

    @Override
    protected IModel<List<GetuigeDto>> getSidebarGetuigenModel() {
        return getuigenModel();
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();

        IModel<List<SidebarExtraItemDto>> extrasModel = dossierModel.map(dossier ->
                dossier.extras() == null ? List.of() : dossier.extras());
        IModel<Boolean> compleetModel = dossierModel.map(dossier ->
                dossier.id() != null && dossier.compleet());

        pageBody.add(
                new RdAlert("betalingMislukt", new ResourceModel("controleren.betaling.mislukt"), RdAlertType.WARNING)
                        .add(new VisibleModelBehavior(LambdaModel.of(() -> betalingMislukt))),
                new RdAlert("bedragGewijzigd", new ResourceModel("controleren.bedrag.gewijzigd"), RdAlertType.WARNING)
                        .add(new VisibleModelBehavior(LambdaModel.of(() -> bedragGewijzigd))),
                new BookmarkablePageLink<>("wijzigDag", DeDagPage.class, parameters()),
                new BookmarkablePageLink<>("wijzigGegevens", JullieGegevensPage.class, parameters()),
                new BookmarkablePageLink<>("wijzigGetuigen", DeGetuigenPage.class, parameters()),
                new BookmarkablePageLink<>("wijzigExtras", ExtrasPage.class, parameters()),
                new Label("registratieType", dossierModel.map(dossier -> dossier.registratieType().getLabel())),
                new Label("ceremonieSoort", dossierModel.map(DossierSamenvattingDto::huwelijkstypeTitel)),
                visibleWhen("taalRij", dossierModel.map(dossier -> dossier.taal() != null),
                        new Label("taal", dossierModel.map(dossier ->
                                Objects.requireNonNull(dossier.taal()).getLabel()))),
                visibleWhen("bezoekersRij", dossierModel.map(dossier -> dossier.aantalBezoekers() != null),
                        new Label("aantalBezoekers", dossierModel.map(dossier ->
                                String.valueOf(dossier.aantalBezoekers())))),
                visibleWhen("datumRij", dossierModel.map(dossier -> dossier.datumTijdHuwelijk() != null),
                        new Label("datum", dossierModel.map(dossier ->
                                Objects.requireNonNull(dossier.datumTijdHuwelijk()).format(DATUM_FORMAT)))),
                visibleWhen("locatieRij", dossierModel.map(dossier ->
                                dossier.huwelijksLocatie() != null && !dossier.huwelijksLocatie().isBlank()),
                        new Label("locatie", dossierModel.map(dossier ->
                                Objects.requireNonNull(dossier.huwelijksLocatie())))),
                visibleWhen("locatiePrijsRij", dossierModel.map(dossier -> dossier.locatiePrijs() != null),
                        new Label("locatiePrijs", dossierModel.map(dossier ->
                                Objects.requireNonNull(dossier.locatiePrijs()).format()))),
                new ListView<>("partners", partnerGegevensModel()) {
                    @Override
                    protected void populateItem(ListItem<PartnerGegevensDto> item) {
                        PartnerGegevensDto partner = item.getModelObject();
                        String gekozenNaam = gekozenNaam(partner);
                        item.add(
                                new Label("naam", naam(partner.voornamen(), partner.achternaam())),
                                new WebMarkupContainer("gekozenNaamRij")
                                        .add(new Label("gekozenNaam", gekozenNaam))
                                        .setVisible(gekozenNaam != null));
                    }
                },
                new ListView<>("getuigen", getuigenModel()) {
                    @Override
                    protected void populateItem(ListItem<GetuigeDto> item) {
                        item.add(new Label("getuigeNaam", item.getModelObject().naam()));
                    }
                },
                new ListView<>("extras", extrasModel) {
                    @Override
                    protected void populateItem(ListItem<SidebarExtraItemDto> item) {
                        SidebarExtraItemDto extra = item.getModelObject();
                        item.add(new Label("extraNaam", extra.naam()));
                        item.add(visibleWhen("extraPrijsContainer",
                                item.getModel().map(waarde -> waarde.prijs() != null),
                                new Label("extraPrijs", item.getModel().map(waarde ->
                                        Objects.requireNonNull(waarde.prijs()).format()))));
                    }
                },
                new WebMarkupContainer("geenExtras")
                        .add(new VisibleModelBehavior(extrasModel.map(List::isEmpty))),
                visibleWhen("maatwerkSectie", dossierModel.map(dossier -> !dossier.maatwerk().isEmpty()),
                        new ListView<>("maatwerk", dossierModel.map(DossierSamenvattingDto::maatwerk)) {
                            @Override
                            protected void populateItem(ListItem<SidebarExtraItemDto> item) {
                                item.add(
                                        new Label("maatwerkNaam", item.getModelObject().naam()),
                                        new Label("maatwerkPrijs", item.getModelObject().prijs().format()));
                            }
                        }),
                visibleWhen("totaalPrijsRij", dossierModel.map(dossier -> dossier.totaalMetMaatwerk() != null),
                        new Label("totaalPrijs", dossierModel.map(dossier ->
                                Objects.requireNonNull(dossier.totaalMetMaatwerk()).format()))),
                new BevestigForm("bevestigForm", compleetModel)
        );
    }

    @Override
    protected void onAfterRender() {
        super.onAfterRender();
        betalingMislukt = false;
        bedragGewijzigd = false;
        getoondBedrag = dossierModel.getObject().totaalMetMaatwerk();
    }

    private WebMarkupContainer visibleWhen(String id, IModel<Boolean> visible, Component child) {
        WebMarkupContainer container = new WebMarkupContainer(id);
        container.add(new VisibleModelBehavior(visible));
        container.add(child);
        return container;
    }

    private IModel<List<PartnerGegevensDto>> partnerGegevensModel() {
        if (partnerGegevensModel == null) {
            partnerGegevensModel = LoadableDetachableModel.of(() -> marriageIntakeService.findPartnerGegevens(dossierId));
        }
        return partnerGegevensModel;
    }

    private IModel<List<GetuigeDto>> getuigenModel() {
        if (getuigenModel == null) {
            getuigenModel = LoadableDetachableModel.of(() -> marriageIntakeService.findGetuigen(dossierId));
        }
        return getuigenModel;
    }

    private PageParameters parameters() {
        return makeDossierPageParameters(dossierId);
    }

    /**
     * De voornamen met de gekozen achternaam, die al de volledige keuze is (bijvoorbeeld "Dëhlano - Jansen");
     * {@code null} zonder keuze.
     */
    private static String gekozenNaam(PartnerGegevensDto partner) {
        return Optional.ofNullable(partner.gekozenAchternaam())
                .filter(gekozen -> !gekozen.isBlank())
                .map(gekozen -> naam(partner.voornamen(), gekozen))
                .orElse(null);
    }

    /** De niet-lege delen van een naam, gescheiden door een spatie. */
    private static String naam(String... delen) {
        return Stream.of(delen)
                .filter(Objects::nonNull)
                .filter(deel -> !deel.isBlank())
                .collect(Collectors.joining(" "));
    }

    private class BevestigForm extends Form<Void> {

        private final IModel<Boolean> compleetModel;

        BevestigForm(String id, IModel<Boolean> compleetModel) {
            super(id);
            this.compleetModel = compleetModel;
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            add(
                    new RdButton("bevestigButton", dossierModel.map(dossier ->
                            getString(moetBetalen(dossier) ? "controleren.bevestig.betalen" : "controleren.bevestig.indienen"))) {
                        @Override
                        public void onSubmit() {
                            bevestigEnBetaal();
                        }

                    }.add(new EnabledModelBehavior(compleetModel)),
                    new NogNietCompleetHint(compleetModel)
            );
        }
    }

    private static boolean moetBetalen(DossierSamenvattingDto dossier) {
        return dossier.totaalMetMaatwerk() != null && dossier.totaalMetMaatwerk().isPositive();
    }

    /**
     * Start de betaling: de burger gaat meteen naar de betaalprovider en komt daarna terug op de
     * {@link BetalingRetourPage}. Kost het dossier niets, dan is het meteen ingediend.
     */
    private void bevestigEnBetaal() {
        BetalingStartResultaat resultaat;
        try {
            resultaat = onlineBetalenService.startBetaling(dossierId, getCurrentBsn(), getoondBedrag,
                    BetalingRetourUrl.voor(dossierId));
        } catch (DossierNietWijzigbaarException e) {
            // De andere partner heeft het dossier al ingediend
            AanvraagStatusPage.respond(dossierId);
            return;
        } catch (DossierNietCompleetException e) {
            setResponsePage(ControlerenPage.class, parameters());
            return;
        } catch (BedragGewijzigdException e) {
            // Dezelfde pagina, nu met het nieuwe bedrag: de burger bevestigt opnieuw
            bedragGewijzigd = true;
            return;
        } catch (TijdslotNietBeschikbaarException e) {
            // De kalender toont zelf de melding dat de gekozen datum en tijd niet meer kunnen
            if (dossierModel.getObject().ceremonieSoort() == CeremonieSoort.GROOT) {
                DatumKiezenPage.respond(dossierId);
            } else {
                DeDagPage.respond(dossierId);
            }
            return;
        } catch (BetalingLooptAlException e) {
            // Niet nog eens laten betalen: wacht op de uitslag van de bank
            setResponsePage(BetalingRetourPage.class, parameters());
            return;
        } catch (OnlineBetalenNietBeschikbaarException e) {
            LOG.warn("Betaling voor dossier {} kon niet starten", dossierId, e);
            setResponsePage(naMislukteBetaling(dossierId));
            return;
        }
        switch (resultaat) {
            case BetalingStartResultaat.NaarBetaalprovider naar -> throw new RedirectToUrlException(naar.redirectUrl());
            case BetalingStartResultaat.IngediendZonderBetaling ignored -> AanvraagStatusPage.respond(dossierId);
        }
    }

    private class NogNietCompleetHint extends WebMarkupContainer {

        private final IModel<Boolean> compleetModel;

        NogNietCompleetHint(IModel<Boolean> compleetModel) {
            super("nogNietCompleetHint");
            this.compleetModel = compleetModel;
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            IModel<List<OntbrekendOnderdeel>> ontbrekendModel =
                    dossierModel.map(DossierSamenvattingDto::ontbrekendeOnderdelen);
            add(
                    new WebMarkupContainer("algemeen")
                            .add(new VisibleModelBehavior(ontbrekendModel.map(List::isEmpty))),
                    new WebMarkupContainer("specifiek")
                            .add(new OntbrekendeOnderdelen(ontbrekendModel))
                            .add(new VisibleModelBehavior(ontbrekendModel.map(l -> !l.isEmpty())))
            );
        }

        @Override
        protected void onConfigure() {
            super.onConfigure();
            setVisible(!compleetModel.getObject());
        }
    }

    private class OntbrekendeOnderdelen extends ListView<OntbrekendOnderdeel> {

        OntbrekendeOnderdelen(IModel<List<OntbrekendOnderdeel>> model) {
            super("onderdelen", model);
        }

        @Override
        protected void populateItem(ListItem<OntbrekendOnderdeel> item) {
            OntbrekendOnderdeel onderdeel = item.getModelObject();
            item.add(new Link<Void>("link") {
                @Override
                public void onClick() {
                    setResponsePage(IntakeStep.pageVoor(onderdeel), parameters());
                }
            }.add(new Label("label", new ResourceModel("intake.sidebar.ontbrekend." + onderdeel.name()))));
        }

    }

}
