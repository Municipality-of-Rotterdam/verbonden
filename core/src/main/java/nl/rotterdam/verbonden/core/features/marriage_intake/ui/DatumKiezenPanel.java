package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TijdslotNietBeschikbaarException;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlert;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlertType;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.date_picker.RdDatePicker;
import org.apache.wicket.markup.ComponentTag;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.head.OnDomReadyHeaderItem;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.wicketstuff.minis.behavior.VisibleModelBehavior;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;

class DatumKiezenPanel extends Panel {

    @SpringBean
    private MarriageIntakeService marriageIntakeService;

    private final UUID dossierId;
    private final boolean directVerder;
    // Eenmalige melding: wordt na het renderen gewist, zodat hij na een refresh niet opnieuw verschijnt
    private boolean boekenMislukt;

    DatumKiezenPanel(String id, UUID dossierId, boolean directVerder) {
        super(id);
        this.dossierId = dossierId;
        this.directVerder = directVerder;
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        add(new TijdslotVervallenAlert("tijdslotVervallen"), new DatumKiezenForm());
    }

    @Override
    protected void onAfterRender() {
        super.onAfterRender();
        boekenMislukt = false;
    }

    /** De melding staat onder de kop en de uitleg van de pagina: scroll ernaartoe, anders mist de burger hem. */
    private class TijdslotVervallenAlert extends RdAlert {

        TijdslotVervallenAlert(String id) {
            super(id, new ResourceModel("datum.kiezen.tijdslot.vervallen"), RdAlertType.WARNING);
            setOutputMarkupId(true);
            add(new VisibleModelBehavior(LoadableDetachableModel.of(
                    () -> boekenMislukt || marriageIntakeService.isTijdslotVervallen(dossierId))));
        }

        @Override
        public void renderHead(IHeaderResponse response) {
            super.renderHead(response);
            response.render(OnDomReadyHeaderItem.forScript(
                    "document.getElementById('%s').scrollIntoView({block: 'center'});".formatted(getMarkupId())));
        }
    }

    private class DatumKiezenForm extends Form<LocalDateTime> {

        private final IModel<LocalDateTime> selectedModel = LoadableDetachableModel.of(
                () -> marriageIntakeService.findDatumTijdHuwelijk(dossierId));

        private DatumKiezenForm() {
            super("datumKiezenForm");
            setModel(selectedModel);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            IModel<Collection<LocalDateTime>> beschikbareSlots = LoadableDetachableModel.of(
                    () -> marriageIntakeService.findAllBeschikbareSlots(dossierId));
            RdDatePicker datePicker = new RdDatePicker("datePicker", selectedModel) {
                @Override
                public String getInput() {
                    var input = super.getInput();
                    if (input != null && input.endsWith("Z")) {
                        ZonedDateTime zoned = ZonedDateTime.parse(input);
                        input = zoned.withZoneSameInstant(ZoneId.of("Europe/Amsterdam")).toLocalDateTime().toString();
                    }
                    return input;
                }

                @Override
                protected void onComponentTag(ComponentTag tag) {
                    super.onComponentTag(tag);
                    // Zonder gekozen datum opent de kalender op vandaag; spring naar de eerste maand met vrije tijden.
                    if (selectedModel.getObject() == null) {
                        beschikbareSlots.getObject().stream()
                                .min(Comparator.naturalOrder())
                                .ifPresent(eerste -> tag.put("visible-date", eerste.toLocalDate().toString()));
                    }
                }
            }.withAvailableDateTimes(beschikbareSlots);
            datePicker.setType(LocalDateTime.class);
            add(datePicker, new RdButton("bevestigButton", new ResourceModel("datum.kiezen.kalender.bevestig")));
        }

        @Override
        protected void onSubmit() {
            LocalDateTime gekozen = selectedModel.getObject();
            if (gekozen == null) {
                return;
            }
            try {
                marriageIntakeService.slaAfspraakOp(dossierId, gekozen.toLocalDate(), gekozen.toLocalTime());
            } catch (TijdslotNietBeschikbaarException e) {
                // Een ander paar was net iets eerder. Toon de kalender opnieuw, met de tijden die nu nog vrij zijn
                boekenMislukt = true;
                selectedModel.detach();
                return;
            }
            if (directVerder) {
                setResponsePage(JullieGegevensPage.class, makeDossierPageParameters(dossierId));
            } else {
                DeDagPage.respond(dossierId);
            }
        }
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(OnDomReadyHeaderItem.forScript("""
                const datePicker = document.querySelector("rods-date-picker");
                if (datePicker) {
                    datePicker.i18n = {
                        ...datePicker.i18n,
                        nl: {
                            ...datePicker.i18n.nl,
                            afspraakLocale: "%s",
                            chooseDatumLabelLocale: "%s",
                            descriptionLocale: "%s",
                            selectLocale: "%s",
                            selectTimeLocale: "%s",
                            timeDescLocale: "%s",
                            confirmLocale: "%s"
                        }
                    };
                }
                """.formatted(
                new ResourceModel("datum.kiezen.kalender.samenvatting.label").getObject(),
                new ResourceModel("datum.kiezen.kalender.title").getObject(),
                new ResourceModel("datum.kiezen.kalender.subtitle").getObject(),
                new ResourceModel("datum.kiezen.kalender.title").getObject(),
                new ResourceModel("datum.kiezen.kalender.tijdslot.title").getObject(),
                new ResourceModel("datum.kiezen.kalender.tijdslot.subtitle.prefix").getObject(),
                new ResourceModel("datum.kiezen.kalender.bevestig").getObject())));
        response.render(OnDomReadyHeaderItem.forScript(SAMENVATTING_PAS_NA_TIJDKEUZE));
    }

    /**
     * Op een desktop toont de kalender onder de tijden een samenvatting met datum en tijd. Klikt de burger op een dag
     * zonder al een tijd te hebben, dan toont de kalender ook een tijd: die van de dag in de kalender. Die dag komt van
     * {@code visible-date}, en de browser leest "2027-01-20" als middernacht UTC, dus staat er "om 01:00". Dit script
     * verbergt die samenvatting tot er een tijd is gekozen. Op mobiel verbergt de kalender hem zelf al.
     */
    private static final String SAMENVATTING_PAS_NA_TIJDKEUZE = """
            customElements.whenDefined("rods-date-picker").then(() => {
                const datePicker = document.querySelector("rods-date-picker");
                if (!datePicker || !datePicker.shadowRoot) {
                    return;
                }
                const stijl = new CSSStyleSheet();
                stijl.replaceSync(":host(:not([data-tijd-gekozen])) .rods-date-panels__footer > p:first-child"
                    + " { visibility: hidden; }");
                datePicker.shadowRoot.adoptedStyleSheets = [...datePicker.shadowRoot.adoptedStyleSheets, stijl];
                const markeerTijdGekozen = () => datePicker.toggleAttribute("data-tijd-gekozen", datePicker.value !== "");
                datePicker.addEventListener("change", markeerTijdGekozen);
                markeerTijdGekozen();
            });
            """;
}
