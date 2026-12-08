package nl.rotterdam.verbonden.core.features.dossier_audit.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButtonAppearance;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.nl_design_system.wicket.components.table.RdDataTable;
import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.features.dossier_audit.application.AuditRaadplegingService;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditRegelDto;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditZoekopdracht;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditZoekresultaat;
import nl.rotterdam.verbonden.core.identity.Roles;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeInstantiation;
import org.apache.wicket.extensions.markup.html.repeater.data.grid.ICellPopulator;
import org.apache.wicket.extensions.markup.html.repeater.data.table.AbstractColumn;
import org.apache.wicket.extensions.markup.html.repeater.data.table.IColumn;
import org.apache.wicket.extensions.markup.html.repeater.util.SortableDataProvider;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.repeater.Item;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.handler.resource.ResourceStreamRequestHandler;
import org.apache.wicket.request.resource.ContentDisposition;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.apache.wicket.util.resource.AbstractResourceStreamWriter;
import org.danekja.java.util.function.serializable.SerializableFunction;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Het auditlog doorzoeken en exporteren, op dossier, medewerker en periode. Alleen voor de rol AUDIT; de service
 * controleert dat ook zelf. Elke zoekopdracht en export komt zelf ook in het auditlog.
 */
@AuthorizeInstantiation(Roles.AUDIT)
public class AuditAdministrationPage extends AdministrationBasePage {

    private static final DateTimeFormatter TIJDSTIP = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

    @SpringBean
    private AuditRaadplegingService auditRaadplegingService;

    private final ZoekFormDto zoekForm = new ZoekFormDto();

    /** {@code null} zolang er niet is gezocht: de pagina openen is nog geen zoekopdracht. */
    private AuditZoekresultaat resultaat;

    public AuditAdministrationPage() {
        WebMarkupContainer resultaatContainer = new WebMarkupContainer("resultaat") {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(resultaat != null);
            }
        };
        resultaatContainer.add(
                new Label("aantal", LambdaModel.of(this::aantalTekst)),
                new RdDataTable<>("regelTable", kolommen(), new RegelDataProvider(), 50)
        );
        pageBody.add(
                new BookmarkablePageLink<>("hashKetenLink", HashKetenPage.class),
                new FeedbackPanel("feedback"),
                new ZoekForm("zoekForm"),
                resultaatContainer
        );
    }

    private String aantalTekst() {
        if (resultaat == null) {
            return "";
        }
        if (resultaat.isOnvolledig()) {
            return resultaat.totaal() + " regels gevonden. De nieuwste " + resultaat.regels().size()
                    + " staan hieronder; exporteer voor alle regels.";
        }
        return resultaat.totaal() == 1 ? "1 regel gevonden." : resultaat.totaal() + " regels gevonden.";
    }

    private static List<IColumn<AuditRegelDto, String>> kolommen() {
        List<IColumn<AuditRegelDto, String>> kolommen = new ArrayList<>();
        kolommen.add(kolom("Tijdstip", regel -> regel.tijdstip().format(TIJDSTIP)));
        kolommen.add(kolom("Medewerker", AuditRegelDto::medewerker));
        kolommen.add(kolom("Actie", regel -> regel.actie().getLabel()));
        kolommen.add(kolom("Dossier", regel -> Objects.toString(regel.dossierId(), "")));
        kolommen.add(kolom("Details", regel -> Objects.toString(regel.details(), "")));
        return kolommen;
    }

    private static IColumn<AuditRegelDto, String> kolom(String titel, SerializableFunction<AuditRegelDto, String> waarde) {
        return new AbstractColumn<>(Model.of(titel)) {
            @Override
            public void populateItem(Item<ICellPopulator<AuditRegelDto>> cellItem, String componentId,
                                     IModel<AuditRegelDto> rowModel) {
                cellItem.add(new Label(componentId, rowModel.map(waarde)));
            }
        };
    }

    private class RegelDataProvider extends SortableDataProvider<AuditRegelDto, String> {

        @Override
        public Iterator<? extends AuditRegelDto> iterator(long first, long count) {
            List<AuditRegelDto> regels = resultaat.regels();
            return regels.subList((int) first, (int) Math.min(first + count, regels.size())).iterator();
        }

        @Override
        public long size() {
            return resultaat == null ? 0 : resultaat.regels().size();
        }

        @Override
        public IModel<AuditRegelDto> model(AuditRegelDto regel) {
            return Model.of(regel);
        }
    }

    private class ZoekForm extends Form<ZoekFormDto> {

        ZoekForm(String id) {
            super(id, Model.of(zoekForm));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            IModel<ZoekFormDto> model = getModel();
            RdButton exporteren = new RdButton("exporteerButton", Model.of("Exporteren (CSV)")) {
                @Override
                public void onSubmit() {
                    zoekopdracht().ifPresent(AuditAdministrationPage.this::exporteer);
                }
            };
            exporteren.setAppearance(RdButtonAppearance.SECONDARY_ACTION);
            add(
                    new RdFormFieldTextInput<>("dossier",
                            LambdaModel.of(model, ZoekFormDto::getDossier, ZoekFormDto::setDossier),
                            Model.of("Dossier-ID")),
                    new RdFormFieldTextInput<>("medewerker",
                            LambdaModel.of(model, ZoekFormDto::getMedewerker, ZoekFormDto::setMedewerker),
                            Model.of("Medewerker (gebruikersnaam)")),
                    new RdFormFieldTextInput<>("van",
                            LambdaModel.of(model, ZoekFormDto::getVan, ZoekFormDto::setVan),
                            Model.of("Vanaf")).setHtmlInputType("date").setModelType(LocalDate.class),
                    new RdFormFieldTextInput<>("tot",
                            LambdaModel.of(model, ZoekFormDto::getTot, ZoekFormDto::setTot),
                            Model.of("Tot en met")).setHtmlInputType("date").setModelType(LocalDate.class),
                    new RdButton("zoekButton", Model.of("Zoeken")) {
                        @Override
                        public void onSubmit() {
                            zoekopdracht().ifPresent(z -> resultaat = auditRaadplegingService.zoek(z));
                        }
                    },
                    exporteren
            );
        }

        private Optional<AuditZoekopdracht> zoekopdracht() {
            ZoekFormDto f = getModelObject();
            UUID dossierId = null;
            if (f.getDossier() != null && !f.getDossier().isBlank()) {
                try {
                    dossierId = UUID.fromString(f.getDossier().strip());
                } catch (IllegalArgumentException e) {
                    error("Dit is geen geldig dossier-ID.");
                    return Optional.empty();
                }
            }
            if (f.getVan() != null && f.getTot() != null && f.getTot().isBefore(f.getVan())) {
                error("De einddatum ligt vóór de begindatum.");
                return Optional.empty();
            }
            return Optional.of(new AuditZoekopdracht(dossierId, f.getMedewerker(), f.getVan(), f.getTot()));
        }
    }

    private void exporteer(AuditZoekopdracht zoekopdracht) {
        byte[] csv = auditRaadplegingService.exporteer(zoekopdracht);
        AbstractResourceStreamWriter stream = new AbstractResourceStreamWriter() {
            @Override
            public void write(OutputStream output) throws IOException {
                output.write(csv);
            }

            @Override
            public String getContentType() {
                return "text/csv; charset=UTF-8";
            }
        };
        getRequestCycle().scheduleRequestHandlerAfterCurrent(
                new ResourceStreamRequestHandler(stream, "auditlog.csv")
                        .setContentDisposition(ContentDisposition.ATTACHMENT));
    }

    static class ZoekFormDto implements Serializable {

        private String dossier;
        private String medewerker;
        private LocalDate van;
        private LocalDate tot;

        String getDossier() {
            return dossier;
        }

        void setDossier(String dossier) {
            this.dossier = dossier;
        }

        String getMedewerker() {
            return medewerker;
        }

        void setMedewerker(String medewerker) {
            this.medewerker = medewerker;
        }

        LocalDate getVan() {
            return van;
        }

        void setVan(LocalDate van) {
            this.van = van;
        }

        LocalDate getTot() {
            return tot;
        }

        void setTot(LocalDate tot) {
            this.tot = tot;
        }
    }
}
