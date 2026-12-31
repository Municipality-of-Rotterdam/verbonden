package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.form_field_checkbox.RdFormFieldCheckbox;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldFileUpload;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BaliebetalingNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BestandNietToegestaanException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBaliebetalingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListBetaalmutatieDto;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.upload.FileUpload;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.lang.Bytes;
import org.apache.wicket.validation.ValidationError;

import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Vastleggen dat het paar aan de balie heeft betaald, met het betaalbewijs: voor de aanvraag (dan wordt het dossier
 * ingediend) of, met de parameter {@value #BETAALMUTATIE}, voor een betaalmutatie.
 */
public class BaliebetalingCreatePage extends DossierBeheerBasePage {

    static final String BETAALMUTATIE = "betaalmutatie";

    /** De betaalmutatie die betaald is, of {@code null} bij de aanvraag. */
    private final ListBetaalmutatieDto betaalmutatie;

    /** Het bedrag dat de medewerker ziet, en dus wat het paar betaalt. */
    private final Bedrag bedrag;

    public BaliebetalingCreatePage(PageParameters params) {
        super(params);
        betaalmutatie = params.get(BETAALMUTATIE).isEmpty() ? null : betaalmutatie(params.get(BETAALMUTATIE).toLong(-1));
        String waarvoor = betaalmutatie == null ? "Aanvraag" : betaalmutatie.omschrijving();
        // Bij een mutatie alleen wat er na verrekening met te veel betaald nog te betalen is
        bedrag = betaalmutatie == null ? dossier.totaalMetBetaalmutaties() : betaalmutatie.teBetalen();
        pageBody.add(
                new Label("titel", "Betaling aan de balie vastleggen - dossier " + dossierId),
                new BookmarkablePageLink<>("terugLink", DossierDetailPage.class, parametersVoor(dossierId, DossierTab.KOSTEN)),
                new Label("waarvoor", waarvoor),
                new Label("bedrag", DossierDetailPage.prijs(bedrag)),
                new Label("gevolg", betaalmutatie == null
                        ? "Na het vastleggen wordt de aanvraag ingediend, net als na een online betaling."
                        : "Na het vastleggen staat de betaalmutatie op Betaald. Het paar ziet hem niet meer bij \"Te betalen\"."),
                new FeedbackPanel("feedback"),
                new CreateBaliebetalingForm("baliebetalingForm")
        );
    }

    /** De betaalmutatie van dit dossier; bij een onbekend id terug naar de detailpagina. */
    private ListBetaalmutatieDto betaalmutatie(long betaalmutatieId) {
        return dossier.betaalmutaties().stream()
                .filter(mutatie -> mutatie.id() == betaalmutatieId)
                .findFirst()
                .orElseThrow(() -> new RestartResponseException(DossierDetailPage.class,
                        parametersVoor(dossierId, DossierTab.KOSTEN)));
    }

    /** De parameters om de betaling van een betaalmutatie aan de balie vast te leggen. */
    static PageParameters parametersVoorMutatie(UUID dossierId, long betaalmutatieId) {
        return parametersVoor(dossierId).set(BETAALMUTATIE, betaalmutatieId);
    }

    private class CreateBaliebetalingForm extends Form<BaliebetalingFormDto> {

        private RdFormFieldFileUpload betaalbewijs;

        CreateBaliebetalingForm(String id) {
            super(id, Model.of(new BaliebetalingFormDto()));
            setMultiPart(true);
            setMaxSize(Bytes.bytes(DossierBestandType.MAX_GROOTTE + 1024 * 1024));
            setFileMaxSize(Bytes.bytes(DossierBestandType.MAX_GROOTTE));
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            String accept = DossierBestandType.extensies(DossierBestandType.BETAALBEWIJS).stream()
                    .map(extensie -> "." + extensie)
                    .collect(Collectors.joining(","));
            RdFormFieldCheckbox betaald = new RdFormFieldCheckbox("betaald",
                    LambdaModel.of(getModel(), BaliebetalingFormDto::isBetaald, BaliebetalingFormDto::setBetaald),
                    Model.of("Er is betaald"));
            betaald.getControl().add(validatable -> {
                if (!Boolean.TRUE.equals(validatable.getValue())) {
                    validatable.error(new ValidationError("Vink aan dat er is betaald."));
                }
            });
            betaalbewijs = new RdFormFieldFileUpload("betaalbewijs",
                    LambdaModel.of(getModel(), BaliebetalingFormDto::getBetaalbewijs, BaliebetalingFormDto::setBetaalbewijs),
                    Model.of("Betaalbewijs"))
                    .withInput(input -> input.add(AttributeModifier.replace("accept", accept)));
            add(
                    betaald,
                    betaalbewijs,
                    new Label("toegestaan", "Een pdf of afbeelding ("
                            + String.join(", ", DossierBestandType.extensies(DossierBestandType.BETAALBEWIJS))
                            + "), maximaal " + DossierBestandType.MAX_GROOTTE / (1024 * 1024) + " MB."),
                    new RdButton("vastleggen", Model.of("Betaling vastleggen"))
            );
        }

        @Override
        protected void onSubmit() {
            FileUpload upload = betaalbewijs.getFileUpload();
            if (upload == null) {
                error("Voeg het betaalbewijs toe.");
                return;
            }
            CreateBaliebetalingDto dto = new CreateBaliebetalingDto(upload.getClientFileName(), upload.getBytes());
            try {
                if (betaalmutatie == null) {
                    dossierAdministrationService.createBaliebetaling(dossierId, bedrag, dto);
                } else {
                    dossierAdministrationService.createBaliebetaling(dossierId, betaalmutatie.id(), bedrag, dto);
                }
                naarDetailPagina(DossierTab.KOSTEN);
            } catch (BaliebetalingNietMogelijkException | BestandNietToegestaanException e) {
                error(e.getMessage());
            }
        }
    }
}
