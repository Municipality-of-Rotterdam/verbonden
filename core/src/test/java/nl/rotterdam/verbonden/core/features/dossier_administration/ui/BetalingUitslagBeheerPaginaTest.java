package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.betaling_administration.application.BetalingAdministrationService;
import nl.rotterdam.verbonden.core.features.betaling_administration.domain.ListBetalingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.OnlineBetalenService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.TestOnlineBetaalService;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagMelding;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagVerwerker;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * De knoppen bij een betaling die op de uitslag wacht, op het tabblad Kosten van de dossierdetails.
 */
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.MEDEWERKER)
class BetalingUitslagBeheerPaginaTest extends BaseWicketTest {

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private OnlineBetalenService onlineBetalenService;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private BetalingAdministrationService betalingAdministrationService;

    @Autowired
    private BetaalUitslagVerwerker verwerker;

    @Autowired
    private TestOnlineBetaalService betaalprovider;

    @AfterEach
    void resetBetaalprovider() {
        betaalprovider.reset();
    }

    @Test
    void wachtendeBetaling_toontDeKnoppen() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);

        tester.startPage(DossierDetailPage.class, kostenTab(dossierId));

        tester.assertVisible(pad("wachtOpUitslag"));
        assertThat(tester.getLastResponseAsString())
                .contains("Wacht op uitslag")
                .contains("Uitslag opvragen")
                .contains("Gelukt vastleggen")
                .contains("Mislukt vastleggen");
        assertThat(tester.getRequestCycle().urlFor(BetalingUitslagVastleggenPage.class,
                BetalingUitslagVastleggenPage.parametersVoor(dossierId, kenmerk, BetaalUitslag.GELUKT)).toString())
                .startsWith("./beheer/dossiers/" + dossierId + "/betalingen/" + kenmerk + "/uitslag-vastleggen");
        assertPaginaSerialiseerbaar();
    }

    @Test
    void afgerondeBetaling_geenKnoppen() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        verwerker.verwerkUitslag(new BetaalUitslagMelding(startBetaling(dossierId), null, null, BetaalUitslag.GELUKT));

        tester.startPage(DossierDetailPage.class, kostenTab(dossierId));

        tester.assertInvisible(pad("wachtOpUitslag"));
    }

    @Test
    void uitslagOpvragen_toontHetResultaatAlsMelding() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);

        tester.startPage(DossierDetailPage.class, kostenTab(dossierId));
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        formTester("uitslagOpvragenForm").submit("uitslagOpvragen");

        tester.assertRenderedPage(DossierDetailPage.class);
        tester.assertContains("kent nog geen uitslag van betaling " + kenmerk);
        assertThat(betaalprovider.opgevraagd()).containsExactly(kenmerk);

        betaalprovider.kentUitslag(kenmerk, BetaalUitslag.GELUKT);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        formTester("uitslagOpvragenForm").submit("uitslagOpvragen");

        tester.assertContains("meldt dat betaling " + kenmerk + " gelukt is");
        tester.assertInvisible(pad("wachtOpUitslag"));
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    void uitslagOpvragen_betaalproviderNietBereikbaar() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        betaalprovider.zetNietBereikbaarBijOpvragen(startBetaling(dossierId));

        tester.startPage(DossierDetailPage.class, kostenTab(dossierId));
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        formTester("uitslagOpvragenForm").submit("uitslagOpvragen");

        tester.assertRenderedPage(DossierDetailPage.class);
        tester.assertContains("De betaalprovider is nu niet bereikbaar.");
    }

    @Test
    void geluktVastleggen_naBevestigingWordtHetDossierIngediend() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);
        tester.startPage(DossierDetailPage.class, kostenTab(dossierId));

        tester.clickLink(pad("geluktVastleggen"));

        tester.assertRenderedPage(BetalingUitslagVastleggenPage.class);
        tester.assertContains("Ja, vastleggen als gelukt");
        tester.assertContains("Daarna wordt de aanvraag ingediend");
        assertPaginaSerialiseerbaar();
        assertThat(betaling(dossierId).status()).as("pas na de bevestiging").isEqualTo(BetalingStatus.GESTART);

        tester.addRequestHeader("sec-fetch-site", "same-origin");
        formTester("vastleggenForm").submit("vastleggen");

        tester.assertRenderedPage(DossierDetailPage.class);
        tester.assertContains("Betaling " + kenmerk + " is vastgelegd als gelukt.");
        assertThat(tester.getLastResponseAsString()).contains("Gelukt (vastgelegd door medewerker)");
        assertThat(betaling(dossierId).uitslagVastgelegdDoor()).isEqualTo("medewerker");
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    void misluktVastleggen() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);

        tester.startPage(BetalingUitslagVastleggenPage.class,
                BetalingUitslagVastleggenPage.parametersVoor(dossierId, kenmerk, BetaalUitslag.MISLUKT));
        tester.assertContains("Daarna kan het paar opnieuw betalen.");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        formTester("vastleggenForm").submit("vastleggen");

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(betaling(dossierId).status()).isEqualTo(BetalingStatus.MISLUKT);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.CONCEPT);
    }

    /** Kwam de uitslag intussen binnen, dan valt er niets meer vast te leggen. */
    @Test
    void vastleggen_vanEenAfgerondeBetaling_gaatTerugNaarHetDossier() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);
        verwerker.verwerkUitslag(new BetaalUitslagMelding(kenmerk, null, null, BetaalUitslag.MISLUKT));

        tester.startPage(BetalingUitslagVastleggenPage.class,
                BetalingUitslagVastleggenPage.parametersVoor(dossierId, kenmerk, BetaalUitslag.GELUKT));

        tester.assertRenderedPage(DossierDetailPage.class);
        tester.assertContains("Betaling " + kenmerk + " wacht niet meer op de uitslag.");
        assertThat(betaling(dossierId).status()).isEqualTo(BetalingStatus.MISLUKT);
    }

    private String startBetaling(UUID dossierId) {
        onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, "https://verbonden.test/retour");
        return betaalprovider.laatsteOpdracht().betalingskenmerk();
    }

    private ListBetalingDto betaling(UUID dossierId) {
        return betalingAdministrationService.findByDossierId(dossierId).getLast();
    }

    private static PageParameters kostenTab(UUID dossierId) {
        return DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.KOSTEN);
    }
}
