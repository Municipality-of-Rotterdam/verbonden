package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import org.apache.wicket.util.tester.FormTester;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class DossierAfspraakPaginaTest extends BaseWicketTest {

    private static final LocalDate VANDAAG = LocalDate.of(2026, 12, 17);
    private static final LocalDate MORGEN = VANDAAG.plusDays(1);
    private static final LocalTime TIJD = LocalTime.of(9, 20);

    @Autowired
    private InstelbareKlok klok;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private CompleetDossierTestData testData;

    private UUID dossierId;

    @BeforeEach
    void maakDossierMetAfspraakMorgen() {
        klok.zetOp(VANDAAG);
        testData.maakBeschikbaarheidVoorKleinHuwelijk();
        dossierId = testData.maakConceptDossier();
        dossierAdministrationService.updateAfspraak(dossierId, MORGEN, TIJD);
    }

    @AfterEach
    void zetKlokTerug() {
        klok.zetTerug();
    }

    @Test
    void datumkiezer_biedtGeenDagenVoorVandaagAan() {
        tester.startPage(DossierAfspraakUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        tester.assertRenderedPage(DossierAfspraakUpdatePage.class);
        assertThat(Jsoup.parse(tester.getLastResponseAsString()).selectFirst("input[type=date]").attr("min"))
                .isEqualTo(VANDAAG.toString());
    }

    @Test
    void datumVoorVandaag_wordtGeweigerdMetMelding() {
        tester.startPage(DossierAfspraakUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        FormTester form = formTester("afspraakForm");
        form.setValue(veld("afspraakForm", "datum"), VANDAAG.minusDays(3).toString());
        form.setValue(veld("afspraakForm", "startTijd"), TIJD.toString());
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("afspraakForm", "opslaan"));

        tester.assertRenderedPage(DossierAfspraakUpdatePage.class);
        tester.assertErrorMessages("Deze datum ligt in het verleden. Kies vandaag of een latere datum.");
        assertThat(dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk())
                .isEqualTo(LocalDateTime.of(MORGEN, TIJD));
    }
}
