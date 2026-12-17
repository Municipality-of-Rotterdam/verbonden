package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierWorkflowService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ToewijzingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveExtrasDto;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.application.TrouwboekjeAdministrationService;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.CreateTrouwboekjeDto;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.TestOnlineBetaalService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;
import static org.assertj.core.api.Assertions.assertThat;

@Transactional
class AanvraagIndienenPageTest extends BaseWicketTest {

    private static final String PAGE_BODY = "pageLayout:pageLayout_body:pageBody:pageBody_body";
    private static final String BEVESTIG_FORM = PAGE_BODY + ":bevestigForm";
    private static final String BEVESTIG_BUTTON = BEVESTIG_FORM + ":bevestigButton";

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private DossierWorkflowService workflowService;

    @Autowired
    private TrouwboekjeAdministrationService trouwboekjeAdministrationService;

    @Autowired
    private TestOnlineBetaalService betaalprovider;

    @Test
    @WithMockUser(username = "999990020")
    void onvolledigDossier_bevestigButtonIsUitgeschakeld() {
        UUID dossierId = testData.maakConceptDossier();

        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));

        tester.assertDisabled(BEVESTIG_BUTTON);
        tester.assertContains("Voordat u alle keuzes kunt bevestigen:");
        tester.assertContains("Uw partner moet inloggen met een eigen DigiD.");
        tester.assertContains("Kies allebei welke achternaam jullie willen gaan gebruiken.");
        tester.assertContains("Vul de gegevens van uw getuigen in.");
        tester.assertContains("Uw gegevens invullen");
        tester.assertContains("Uw getuigen doorgeven");
    }

    @Test
    @WithMockUser(username = "999990020")
    void controlerenToontCorrecteDagnaamEnBevestigingsinformatieVoorDeKnop() {
        UUID dossierId = testData.maakCompleetDossier();

        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));

        String html = tester.getLastResponseAsString();
        assertThat(html)
                .contains("Uw ceremonie")
                .contains("Controleer of alle gegevens kloppen.")
                .contains("Na uw betaling krijgt u een bevestiging per e-mail.")
                .contains("Uw reservering blijft 3 dagen geldig. In die 3 dagen kunt u uw keuzes gratis aanpassen. Daarna kunt u niets meer aanpassen.")
                .contains("Wilt u na die 3 dagen afzeggen? Dan betaalt u \u20AC 50 administratiekosten.")
                .contains("rd-status-icon rd-status-icon--current-check")
                .doesNotContain("<dialog");
        String confirmButtonMarkupId = tester.getComponentFromLastRenderedPage(BEVESTIG_BUTTON).getMarkupId();
        assertThat(html.indexOf("Controleer uw keuzes goed."))
                .isLessThan(html.indexOf("id=\"" + confirmButtonMarkupId + "\""));
    }

    @Test
    @WithMockUser(username = "999990020")
    void controlerenToontBoekjeNaamMetTrouwboekjeVoorvoegsel() {
        long trouwboekjeId = trouwboekjeAdministrationService.create(new CreateTrouwboekjeDto(
                "Bordeaux", "Bordeaux", null, Bedrag.of("42.50"), null, null));
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.slaExtrasOp(dossierId, new SaveExtrasDto(false, false, trouwboekjeId, false));

        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));

        tester.assertContains("Trouwboekje bordeaux");
    }

    @Test
    @WithMockUser(username = "999990020")
    void statusWordtOnderControlerenInDeSidebarGetoond() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.dienIn(dossierId);

        tester.startPage(AanvraagStatusPage.class, makeDossierPageParameters(dossierId));

        String html = tester.getLastResponseAsString();
        int controlerenSection = html.indexOf("rd-keuzes-section rd-progress-review");
        assertThat(html.indexOf("Controleren", controlerenSection))
                .isLessThan(html.indexOf("rd-keuzes-status", controlerenSection));
        tester.assertVisible(PAGE_BODY + ":keuzesSidebar:controlerenSection:statusContainer");
    }

    @Test
    @WithMockUser(username = "999990020")
    void betaaldDossier_knopIsBevestigenEnBetalenEnGaatNaarDeBetaalprovider() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));
        tester.assertEnabled(BEVESTIG_BUTTON);
        tester.assertContains("Bevestig en betaal");
        assertPaginaSerialiseerbaar();

        tester.getRequest().setHeader("Origin", "http://localhost");
        tester.newFormTester(BEVESTIG_FORM).submit("bevestigButton");

        assertThat(tester.getLastResponse().getRedirectLocation()).startsWith(TestOnlineBetaalService.BETAALPAGINA);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.CONCEPT);
        betaalprovider.reset();
    }

    @Test
    @WithMockUser(username = "999990020")
    void gratisDossier_bevestigenDientMeteenInEnToontStatuspagina() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));
        tester.assertContains("Bevestig");

        // Zoals een browser: anders weigert Wicket's CSRF-bescherming de POST.
        tester.getRequest().setHeader("Origin", "http://localhost");
        tester.newFormTester(BEVESTIG_FORM).submit("bevestigButton");

        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
        tester.assertRenderedPage(AanvraagStatusPage.class);
        tester.assertContains("We hebben uw aanvraag ontvangen. De gemeente gaat die nu bekijken.");
        tester.assertContains("Wat gebeurt er nu\\?");
        assertThat(tester.getLastResponseAsString()).doesNotContain("bevestigButton");
    }

    @Test
    @WithMockUser(username = "999990020")
    void extraStapNavigeertNaarControlerenEnTerug() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(ExtrasPage.class, makeDossierPageParameters(dossierId));
        tester.assertEnabled(PAGE_BODY + ":volgendeStapContainer:volgendeStap");

        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        tester.clickLink(PAGE_BODY + ":volgendeStapContainer:volgendeStap");

        tester.assertRenderedPage(ControlerenPage.class);
        tester.assertContains("Controleren");
        tester.assertContains("Samenvatting");
        tester.assertContains("Uw gegevens");
        tester.assertContains("Uw getuigen");
        tester.assertContains("Totaal bedrag");
        // Een gratis ceremonie toont het totaal als € 0, zodat het paar ziet dat er niets te betalen is
        tester.assertContains("€&nbsp;<span>0</span>");
        tester.assertEnabled(PAGE_BODY + ":bevestigForm:bevestigButton");

        tester.assertEnabled(PAGE_BODY + ":vorigeStapContainer:vorigeStap");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        tester.clickLink(PAGE_BODY + ":vorigeStapContainer:vorigeStap");

        tester.assertRenderedPage(ExtrasPage.class);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        tester.clickLink(PAGE_BODY + ":vorigeStapContainer:vorigeStap");
        tester.assertRenderedPage(DeGetuigenPage.class);
        assertThat(SidebarStatusIconen.statusIcoon(tester.getLastResponseAsString(), IntakeStep.EXTRAS).getAttribute("class"))
                .contains("rd-status-icon--complete");
    }

    @Test
    @WithMockUser(username = "999990020")
    void ingediendDossier_wijzigpaginaStuurtDoorNaarStatuspagina() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.dienIn(dossierId);

        tester.startPage(DeGetuigenPage.class, makeDossierPageParameters(dossierId));
        tester.assertRenderedPage(AanvraagStatusPage.class);

        tester.startPage(DatumKiezenPage.class, makeDossierPageParameters(dossierId));
        tester.assertRenderedPage(AanvraagStatusPage.class);

        tester.startPage(MarriageIntakePage.class);
        tester.assertRenderedPage(AanvraagStatusPage.class);
    }

    @Test
    @WithMockUser(username = "999990020")
    void conceptDossier_statuspaginaStuurtDoorNaarDeDag() {
        UUID dossierId = testData.maakCompleetDossier();

        tester.startPage(AanvraagStatusPage.class, makeDossierPageParameters(dossierId));

        tester.assertRenderedPage(DeDagPage.class);
    }

    @ParameterizedTest
    @CsvSource({
            "INGEDIEND, Uw aanvraag is ontvangen",
            "TOEGEWEZEN, Uw aanvraag ligt bij een medewerker",
            "IN_BEHANDELING, Uw aanvraag is in behandeling",
            "WACHT_OP_AANVULLING, De gemeente heeft nog gegevens van u nodig",
            "WACHT_OP_BETALING, Uw aanvraag wacht op betaling",
            "WACHT_OP_CEREMONIE, Uw aanvraag wacht op de ceremonie",
            "AKTE_PASSEREN, De gemeente maakt uw akte in orde",
            "AKTE_GEPASSEERD, Uw akte is ondertekend"
    })
    @WithMockUser(username = "999990020", roles = "BEHEER")
    void ingediendDossier_statuspaginaToontHuidigeStatus(DossierStatus status, String heading) {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.dienIn(dossierId);
        if (status != DossierStatus.INGEDIEND) {
            workflowService.wijsToe(List.of(new ToewijzingDto(dossierId, "123", null)));
            if (status != DossierStatus.TOEGEWEZEN) {
                workflowService.wijzigStatus(dossierId, status);
            }
        }

        tester.startPage(AanvraagStatusPage.class, makeDossierPageParameters(dossierId));

        tester.assertRenderedPage(AanvraagStatusPage.class);
        tester.assertContains(heading);
        tester.assertVisible(PAGE_BODY + ":vervolg");
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(status);
        assertThat(tester.getLastResponseAsString()).doesNotContain("aanvraag.status." + status.name());
    }

    @Test
    @WithMockUser(username = "999990020", roles = "BEHEER")
    void geannuleerdDossier_isNietMeerToegankelijk() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.dienIn(dossierId);
        dossierAdministrationService.annuleer(dossierId);

        tester.startPage(AanvraagStatusPage.class, makeDossierPageParameters(dossierId));

        tester.assertRenderedPage(MarriageIntakePage.class);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.GEANNULEERD);
    }
}
