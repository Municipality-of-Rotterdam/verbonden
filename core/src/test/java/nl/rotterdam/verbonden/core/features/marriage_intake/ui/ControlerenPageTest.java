package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.TestOnlineBetaalService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.OnlineBetalenService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import org.apache.wicket.util.tester.FormTester;
import org.apache.wicket.util.tester.TagTester;
import org.junit.jupiter.api.Test;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SidebarExtraItemDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveExtrasDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;
import static org.assertj.core.api.Assertions.assertThat;

@Transactional
class ControlerenPageTest extends BaseWicketTest {

    private static final String PAGE_BODY = "pageLayout:pageLayout_body:pageBody:pageBody_body";

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private OnlineBetalenService onlineBetalenService;

    @Autowired
    private TestOnlineBetaalService betaalprovider;

    @Test
    @WithMockUser(username = "999990020")
    void stapnavigatieVolgtDeVolgordeVanDeStappen() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(JullieGegevensPage.class, makeDossierPageParameters(dossierId));

        click("volgendeStapContainer:volgendeStap");
        tester.assertRenderedPage(DeGetuigenPage.class);

        click("vorigeStapContainer:vorigeStap");
        tester.assertRenderedPage(JullieGegevensPage.class);

        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));
        tester.assertInvisible(PAGE_BODY + ":volgendeStapContainer");
        click("vorigeStapContainer:vorigeStap");
        tester.assertRenderedPage(ExtrasPage.class);
    }

    @Test
    @WithMockUser(username = "999990020")
    void sidebarToontAfgerondeOnvoltooideEnActieveStapstatussen() {
        UUID dossierId = testData.maakConceptDossier();
        tester.startPage(DeGetuigenPage.class, makeDossierPageParameters(dossierId));

        assertThat(statusIcoon(IntakeStep.MIJN_DAG).getAttribute("class")).contains("rd-status-icon--complete");
        assertThat(statusIcoon(IntakeStep.DE_DAG).getAttribute("class")).contains("rd-status-icon--upcoming");
        assertThat(statusIcoon(IntakeStep.DE_GETUIGEN).getAttribute("class")).contains("rd-status-icon--current");
        assertThat(statusIcoon(IntakeStep.DE_GETUIGEN).getValue()).isEqualTo("4");
        assertThat(statusIcoon(IntakeStep.EXTRAS).getAttribute("class")).contains("rd-status-icon--upcoming");
    }

    @Test
    @WithMockUser(username = "999990020")
    void extrasBlijvenAfgerondNaDoorlopenOokInEenNieuweSessie() {
        UUID dossierId = testData.maakConceptDossier();
        tester.startPage(ExtrasPage.class, makeDossierPageParameters(dossierId));

        // Terug naar de vorige stap telt niet als doorlopen
        click("vorigeStapContainer:vorigeStap");
        tester.startPage(DeDagPage.class, makeDossierPageParameters(dossierId));
        assertThat(statusIcoon(IntakeStep.EXTRAS).getAttribute("class")).contains("rd-status-icon--upcoming");

        marriageIntakeService.slaAantalBezoekersOp(dossierId, 4);
        tester.startPage(ExtrasPage.class, makeDossierPageParameters(dossierId));
        click("volgendeStapContainer:volgendeStap");
        tester.assertRenderedPage(ControlerenPage.class);

        // Een nieuwe request zonder extra URL-parameters: de voortgang komt uit het dossier
        tester.startPage(DeDagPage.class, makeDossierPageParameters(dossierId));
        assertThat(statusIcoon(IntakeStep.EXTRAS).getAttribute("class")).contains("rd-status-icon--complete");
    }

    @Test
    @WithMockUser(username = "999990020")
    void sidebarToontAantalMensenEnLocatiekostenZodraDieBekendZijn() {
        UUID dossierId = testData.maakCompleetDossier();
        DossierSamenvattingDto dossier = marriageIntakeService.findByDossierId(dossierId);
        tester.startPage(DeGetuigenPage.class, makeDossierPageParameters(dossierId));

        tester.assertLabel(pad("aantalMensen"), String.valueOf(dossier.aantalBezoekers()));
        tester.assertLabel(pad("locatieLabel"), dossier.huwelijksLocatie());
        tester.assertLabel(pad("locatiePrijs"), dossier.locatiePrijs().format());
        tester.assertInvisible(pad("extrasNogNiet"));
        // De locatiekosten staan bij de locatie, niet nog eens bij de extra's
        assertThat(dossier.extras()).extracting(SidebarExtraItemDto::naam).doesNotContain("Kosten trouwlocatie");
    }

    @Test
    @WithMockUser(username = "999990020")
    void sidebarToontNogGeenLocatiekostenZonderTijdslot() {
        UUID dossierId = testData.maakConceptDossier();

        tester.startPage(DeGetuigenPage.class, makeDossierPageParameters(dossierId));

        // Bij een klein huwelijk ligt het aantal mensen vast, dus dat is al zonder tijdslot bekend
        tester.assertVisible(pad("aantalMensenRij"));
        tester.assertLabel(pad("aantalMensen"), "4");
        // De locatie hoort vast bij een klein huwelijk; de kosten volgen pas uit het gekozen tijdslot
        tester.assertVisible(pad("locatieGekozen"));
        tester.assertInvisible(pad("locatiePrijsContainer"));
        // Het vaste aantal mensen staat al bij de extra's, dus geen melding dat er nog niets gekozen is
        tester.assertInvisible(pad("extrasNogNiet"));
    }

    @Test
    @WithMockUser(username = "999990020")
    void samenvattingEnSidebarTonenDeTitelVanHetHuwelijkstype() {
        UUID dossierId = testData.maakCompleetDossier();
        CeremonieSoort soort = marriageIntakeService.findByDossierId(dossierId).ceremonieSoort();
        String titel = marriageIntakeService.findAllMarriageTypes().stream()
                .filter(type -> type.soort() == soort)
                .map(IntakeMarriageTypeDto::titel)
                .findFirst().orElseThrow();
        // Anders toetst deze test niet dat de titel getoond wordt in plaats van het label van de soort
        assertThat(titel).isNotEqualTo(soort.getLabel());

        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));

        tester.assertLabel(pad("ceremonieSoort"), titel);
        tester.assertLabel(pad("ceremonieSoortLabel"), titel);
        assertThat(tester.getLastResponseAsString())
                .doesNotContain("ceremoniePrijs")
                .contains("Kosten trouwlocatie");
    }

    @Test
    @WithMockUser(username = "999990020")
    void maatwerkStaatInDeSamenvattingEnTeltMeeInHetTotaal() {
        UUID dossierId = testData.maakCompleetDossier();
        dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Livestream van de ceremonie", Bedrag.of("75.00")));

        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));

        assertThat(tester.getLastResponseAsString())
                .contains("Afgesproken met de gemeente", "Livestream van de ceremonie", "Bevestig en betaal");
        tester.assertLabel(pad("totaalPrijs"), Bedrag.of("75.00").format());
        assertPaginaSerialiseerbaar();
    }

    @Test
    @WithMockUser(username = "999990020")
    void maatwerkToegevoegdTerwijlDePaginaOpenStaat_burgerZietEerstHetNieuweBedrag() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));
        dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Livestream van de ceremonie", Bedrag.of("75.00")));

        bevestig();

        tester.assertRenderedPage(ControlerenPage.class);
        assertThat(tester.getLastResponseAsString()).contains("Het totaalbedrag is veranderd.");
        tester.assertLabel(pad("totaalPrijs"), Bedrag.of("75.00").format());
        assertThat(onlineBetalenService.findLaatsteBetaling(dossierId)).isEmpty();
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.CONCEPT);

        bevestig();

        assertThat(betaalprovider.laatsteOpdracht().bedrag()).isEqualTo(Bedrag.of("75.00"));
        betaalprovider.reset();
    }

    private void bevestig() {
        FormTester form = tester.newFormTester(PAGE_BODY + ":bevestigForm");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit("bevestigButton");
    }

    @Test
    @WithMockUser(username = "999990020")
    void zonderMaatwerk_geenKopVoorMaatwerk() {
        UUID dossierId = testData.maakCompleetDossier();

        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));

        assertThat(tester.getLastResponseAsString()).doesNotContain("Afgesproken met de gemeente");
    }

    @Test
    @WithMockUser(username = "999990020")
    void samenvattingToontTaalEnAantalBezoekers() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));

        assertThat(tester.getLastResponseAsString())
                .contains("Taal van de ceremonie")
                .contains("Nederlands")
                .contains("Aantal mensen");
    }

    @Test
    @WithMockUser(username = "999990020")
    void samenvattingEnSidebarSchrijvenKoppenMetAlleenEenHoofdletterAanHetBegin() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));

        assertThat(tester.getLastResponseAsString())
                .contains("Soort ceremonie")
                .contains("Datum en tijd")
                .doesNotContain("soort Ceremonie")
                .doesNotContain("Soort Ceremonie")
                .doesNotContain("Datum en Tijd");
    }

    @Test
    @WithMockUser(username = "999990020")
    void totaalStaatInDeSamenvattingEnBevestigenDaarbuiten() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.slaExtrasOp(dossierId, new SaveExtrasDto(false, false, null, true));
        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));

        String html = tester.getLastResponseAsString();
        assertThat(html).contains("rd-intake-content--unbordered");
        String samenvatting = TagTester.createTagByAttribute(html, "class", "rd-controleer-kaart").getValue();
        assertThat(samenvatting).contains("rd-controleer-totaal").doesNotContain("rd-controleer-bevestigen");
        assertThat(TagTester.createTagByAttribute(html, "class", "rd-controleer-bevestigen")).isNotNull();
    }

    @Test
    @WithMockUser(username = "999990020")
    void toontDeEigenNaamEnDeGekozenNaamInDeGekozenVolgorde() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 1, "Dëhlano - Jansen");

        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));

        assertThat(tester.getLastResponseAsString())
                .containsPattern(">Pieter Jansen</strong>")
                .containsPattern(">Pieter Dëhlano - Jansen</strong>")
                .doesNotContain("Pieter Jansen - ");
    }

    @Test
    @WithMockUser(username = "999990020")
    void zonderKeuzeGeenGekozenNaam() {
        UUID dossierId = testData.maakConceptDossier();

        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));

        assertThat(tester.getLastResponseAsString())
                .containsPattern(">Pieter Jansen</strong>")
                .doesNotContain("Gekozen naam");
    }

    private void click(String linkId) {
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        tester.clickLink(PAGE_BODY + ":" + linkId);
    }

    private TagTester statusIcoon(IntakeStep step) {
        return SidebarStatusIconen.statusIcoon(tester.getLastResponseAsString(), step);
    }
}
