package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;

@Transactional
class DossierUitnodigingPageTest extends BaseWicketTest {

    private static final String PARTNER_2 = "999990093";
    private static final String FORM = "pageLayout:pageLayout_body:pageBody:pageBody_body:form";

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Test
    @WithMockUser(username = PARTNER_2)
    void dossierlinkToontUitnodigingZonderTeKoppelen() {
        UUID dossierId = maakDossierVanPartner1();

        tester.startPage(MarriageIntakePage.class, dossierParameters(dossierId));

        tester.assertRenderedPage(DossierUitnodigingPage.class);
        tester.assertContains("Ja, ik wil!");
        assertThat(marriageIntakeService.findDossierIdByBsn(new BurgerServiceNummer(PARTNER_2))).isEmpty();
    }

    @Test
    @WithMockUser(username = PARTNER_2)
    void bevestigenKoppeltEnToontJullieGegevens() {
        UUID dossierId = maakDossierVanPartner1();
        tester.startPage(DossierUitnodigingPage.class, dossierParameters(dossierId));

        // Zoals een browser: anders weigert Wicket's CSRF-bescherming de POST.
        tester.getRequest().setHeader("Origin", "http://localhost");
        tester.newFormTester("pageLayout:pageLayout_body:pageBody:pageBody_body:form")
                .submit("accepteerButton");

        assertThat(marriageIntakeService.findDossierIdByBsn(new BurgerServiceNummer(PARTNER_2))).contains(dossierId);
        tester.assertRenderedPage(JullieGegevensPage.class);
    }

    @Test
    @WithMockUser(username = PARTNER_2)
    void nogmaalsBevestigenToontJullieGegevensZonderFout() {
        UUID dossierId = maakDossierVanPartner1();
        DossierUitnodigingPage uitnodiging = tester.startPage(DossierUitnodigingPage.class, dossierParameters(dossierId));
        tester.getRequest().setHeader("Origin", "http://localhost");
        tester.newFormTester(FORM).submit("accepteerButton");

        // De tweede klik komt binnen op dezelfde, al getoonde uitnodigingspagina.
        tester.startPage(uitnodiging);
        tester.getRequest().setHeader("Origin", "http://localhost");
        tester.newFormTester(FORM).submit("accepteerButton");

        tester.assertRenderedPage(JullieGegevensPage.class);
        assertThat(marriageIntakeService.findPartnerGegevens(dossierId)).hasSize(2);
    }

    @Test
    @WithMockUser(username = PARTNER_2)
    void formulierWordtMaarEenKeerVerstuurd() {
        UUID dossierId = maakDossierVanPartner1();

        tester.startPage(DossierUitnodigingPage.class, dossierParameters(dossierId));

        String html = tester.getLastResponseAsString();
        assertThat(html).containsPattern("<form[^>]*data-eenmaal-versturen");
        assertThat(html).containsPattern("<script[^>]*eenmaal-versturen");
    }

    @Test
    @WithMockUser(username = PARTNER_2)
    void metEigenConcept_waarschuwtDatDatVervalt() {
        UUID dossierId = maakDossierVanPartner1();
        maakDossier(PARTNER_2);

        tester.startPage(MarriageIntakePage.class, dossierParameters(dossierId));

        tester.assertRenderedPage(DossierUitnodigingPage.class);
        tester.assertContains("Dan stopt uw eigen aanvraag");
    }

    @Test
    @WithMockUser(username = PARTNER_2)
    void eigenDossierMetPartner_uitnodigingKanNiet() {
        UUID dossierId = maakDossierVanPartner1();
        UUID eigenDossierId = maakDossier(PARTNER_2);
        marriageIntakeService.acceptInvitation(eigenDossierId, new BurgerServiceNummer("999990202"));

        tester.startPage(MarriageIntakePage.class, dossierParameters(dossierId));

        tester.assertRenderedPage(MarriageIntakePage.class);
        tester.assertContains("Daarom kunt u deze uitnodiging niet accepteren");
        assertThat(marriageIntakeService.findDossierIdByBsn(new BurgerServiceNummer(PARTNER_2))).contains(eigenDossierId);
    }

    private UUID maakDossier(String bsn) {
        return marriageIntakeService.create(new CreateDossierDto(
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), null, new BurgerServiceNummer(bsn)));
    }

    private UUID maakDossierVanPartner1() {
        return marriageIntakeService.create(new CreateDossierDto(
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), null, new BurgerServiceNummer("999990111")));
    }

    private static PageParameters dossierParameters(UUID dossierId) {
        return new PageParameters().add("dossierId", dossierId.toString());
    }
}
