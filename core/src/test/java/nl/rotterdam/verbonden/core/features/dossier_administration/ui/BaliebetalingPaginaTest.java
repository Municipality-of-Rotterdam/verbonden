package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBaliebetalingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBijlageType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import org.apache.wicket.util.file.File;
import org.apache.wicket.util.tester.FormTester;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "medewerker", roles = Roles.MEDEWERKER)
class BaliebetalingPaginaTest extends BaseWicketTest {

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private CompleetDossierTestData testData;

    @TempDir
    private Path tempDir;

    @Test
    void aanvraagAanDeBalieBetaald_dientHetDossierIn() throws IOException {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.KOSTEN));
        tester.assertVisible(pad("baliebetalingVastleggen"));
        // Een dossier dat geld kost, dient in via de betaling, niet met de knop Indienen
        tester.assertInvisible(pad("indienen"));
        assertThat(tester.getLastResponseAsString())
                .contains("Er moet nog een betaling worden verwerkt.")
                .contains("wordt het dossier direct ingediend.");
        // Gemount onder /beheer, zodat de pagina achter de beheerbeveiliging valt en niet op /wicket/bookmarkable
        assertThat(tester.getLastResponseAsString()).contains("/" + dossierId + "/baliebetaling\"");
        tester.clickLink(pad("baliebetalingVastleggen"));
        tester.assertRenderedPage(BaliebetalingCreatePage.class);
        assertThat(tester.getLastResponseAsString())
                .contains("Aanvraag", "accept=\".pdf,.jpg,.jpeg,.png,.gif,.webp,.tif,.tiff,.heic,.heif\"");
        assertPaginaSerialiseerbaar();

        FormTester form = formTester("baliebetalingForm");
        form.setValue(veld("baliebetalingForm", "betaald"), true);
        form.setFile(veld("baliebetalingForm", "betaalbewijs"), new File(pdf().toFile()), "application/pdf");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("baliebetalingForm", "vastleggen"));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).contains("Aan de balie, vastgelegd door medewerker");
        assertThat(dossierAdministrationService.findDetail(dossierId).status()).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    void gratisDossier_toontIndienenEnGeenBetalingAanDeBalie() {
        UUID dossierId = testData.maakCompleetDossier();

        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.KOSTEN));

        tester.assertVisible(pad("indienen"));
        tester.assertInvisible(pad("baliebetalingVastleggen"));
        assertThat(tester.getLastResponseAsString()).doesNotContain("Er moet nog een betaling worden verwerkt.");
    }

    @Test
    void zonderVinkje_legtNietsVast() throws IOException {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        tester.startPage(BaliebetalingCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        FormTester form = formTester("baliebetalingForm");
        form.setFile(veld("baliebetalingForm", "betaalbewijs"), new File(pdf().toFile()), "application/pdf");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("baliebetalingForm", "vastleggen"));

        tester.assertErrorMessages("Vink aan dat er is betaald.");
        assertThat(dossierAdministrationService.findDetail(dossierId).betalingen()).isEmpty();
    }

    /** Het paar betaalde het bedrag op het scherm; intussen toegevoegd maatwerk is dus niet betaald. */
    @Test
    void bedragIntussenGewijzigd_legtNietsVast() throws IOException {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        tester.startPage(BaliebetalingCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Livestream van de ceremonie", Bedrag.of("75.00")));
        Bedrag nieuw = dossierAdministrationService.findDetail(dossierId).totaalMetBetaalmutaties();

        FormTester form = formTester("baliebetalingForm");
        form.setValue(veld("baliebetalingForm", "betaald"), true);
        form.setFile(veld("baliebetalingForm", "betaalbewijs"), new File(pdf().toFile()), "application/pdf");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("baliebetalingForm", "vastleggen"));

        tester.assertRenderedPage(BaliebetalingCreatePage.class);
        assertThat(tester.getLastResponseAsString())
                .contains("Het bedrag is intussen gewijzigd naar € " + nieuw.format());
        assertThat(dossierAdministrationService.findDetail(dossierId).betalingen()).isEmpty();
        assertThat(dossierAdministrationService.findDetail(dossierId).status()).isEqualTo(DossierStatus.CONCEPT);
    }

    @Test
    void zonderBetaalbewijs_legtNietsVast() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        tester.startPage(BaliebetalingCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        FormTester form = formTester("baliebetalingForm");
        form.setValue(veld("baliebetalingForm", "betaald"), true);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("baliebetalingForm", "vastleggen"));

        tester.assertErrorMessages("Voeg het betaalbewijs toe.");
        assertThat(dossierAdministrationService.findDetail(dossierId).betalingen()).isEmpty();
    }

    @Test
    void betaalmutatieAanDeBalieBetaald_staatOpBetaald() throws IOException {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        testData.createBaliebetaling(dossierId,
                new CreateBaliebetalingDto("kassabon.pdf", Files.readAllBytes(pdf())));
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Trouwboekje Luxe (bijbesteld)", Bedrag.of("25.00")));
        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.KOSTEN));
        tester.assertInvisible(pad("baliebetalingVastleggen"));
        assertThat(tester.getLastResponseAsString()).contains("/" + dossierId + "/baliebetaling/" + mutatieId + "\"");
        tester.clickLink(pad("aanDeBalieBetaald"));
        tester.assertRenderedPage(BaliebetalingCreatePage.class);
        assertThat(tester.getLastResponseAsString()).contains("Trouwboekje Luxe (bijbesteld)", DossierDetailPage.prijs(Bedrag.of("25.00")));

        FormTester form = formTester("baliebetalingForm");
        form.setValue(veld("baliebetalingForm", "betaald"), true);
        form.setFile(veld("baliebetalingForm", "betaalbewijs"), new File(pdf().toFile()), "application/pdf");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("baliebetalingForm", "vastleggen"));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(dossierAdministrationService.findDetail(dossierId).betaalmutaties())
                .singleElement()
                .satisfies(mutatie -> assertThat(mutatie.id()).isEqualTo(mutatieId))
                .satisfies(mutatie -> assertThat(mutatie.betaald()).isTrue());
        tester.assertInvisible(pad("aanDeBalieBetaald"));
    }

    @Test
    void betaalbewijs_heeftGeenVerwijderknopEnIsGeenKeuzeBijBestandToevoegen() throws IOException {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        testData.createBaliebetaling(dossierId,
                new CreateBaliebetalingDto("kassabon.pdf", Files.readAllBytes(pdf())));

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.BESTANDEN));

        assertThat(tester.getLastResponseAsString())
                .contains("kassabon.pdf", DossierBijlageType.BETAALBEWIJS.getLabel())
                .doesNotContain("Verwijderen")
                .doesNotContain("value=\"" + DossierBijlageType.BETAALBEWIJS.name() + "\"");
    }

    private Path pdf() throws IOException {
        Path pdf = tempDir.resolve("kassabon.pdf");
        Files.writeString(pdf, "%PDF-1.7 kassabon", StandardCharsets.US_ASCII);
        return pdf;
    }
}
