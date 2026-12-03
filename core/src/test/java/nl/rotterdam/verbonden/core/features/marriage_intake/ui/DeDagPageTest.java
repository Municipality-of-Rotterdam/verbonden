package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Transactional
class DeDagPageTest extends BaseWicketTest {

    private static final String PAGE_BODY = "pageLayout:pageLayout_body:pageBody:pageBody_body:";

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void meldingIsVerborgenTotEenKaartWordtAangeklikt() {
        startPage(maakDossier(CeremonieSoort.GROOT));

        tester.assertInvisible(PAGE_BODY + "kaarten:nietBeschikbaarAlert");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void groteCeremonie_klikOpTrouwambtenaar_meldtDatKiezenNogNietMogelijkIs() {
        startPage(maakDossier(CeremonieSoort.GROOT));

        klikOp("babsLink");

        tester.assertVisible(PAGE_BODY + "kaarten:nietBeschikbaarAlert");
        tester.assertContains("Het kiezen van een trouwambtenaar is op dit moment nog niet mogelijk");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void groteCeremonie_klikOpLocatie_meldtDatKiezenNogNietMogelijkIs() {
        startPage(maakDossier(CeremonieSoort.GROOT));

        klikOp("locatieLink");

        tester.assertContains("Het kiezen van een trouwlocatie is op dit moment nog niet mogelijk");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void kleineCeremonie_introNoemtDeGratisCeremonieEnDatumkiezer() {
        startPage(maakDossier(CeremonieSoort.KLEIN));

        tester.assertContains("U hebt gekozen voor een gratis ceremonie.");
        tester.assertContains("Die is altijd op maandagochtend in de Felicitatiezaal van het stadhuis.");
        tester.assertContains("De gemeente kiest de trouwambtenaar.");
        tester.assertContains("Kies hieronder een datum en tijd voor de ceremonie. Vul daarna de gegevens in van u en uw partner.");
        tester.assertContains("rods-date-picker");
        tester.assertInvisible(PAGE_BODY + "kaarten");
        tester.assertContainsNot("kleine ceremonie");
    }

    @ParameterizedTest
    @EnumSource(value = CeremonieSoort.class, names = {"KLEIN", "MIDDELGROOT"})
    @WithMockUser(username = "999990007", roles = "BURGER")
    void kleineEnMiddelgroteCeremonieTonenDirectDeDatumkiezer(CeremonieSoort soort) {
        startPage(maakDossier(soort));

        tester.assertVisible(PAGE_BODY + "datumKiezenPanel");
        tester.assertInvisible(PAGE_BODY + "kaarten");
        tester.assertInvisible(PAGE_BODY + "volgendeStapContainer");
        tester.assertContains("rods-date-picker");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void groteCeremonie_introLaatJullieZelfBeginnenBijHetBelangrijksteOnderdeel() {
        startPage(maakDossier(CeremonieSoort.GROOT));

        tester.assertContains("Begin bij het onderdeel dat u het belangrijkst vindt");
        tester.assertVisible(PAGE_BODY + "kaarten");
        tester.assertVisible(PAGE_BODY + "volgendeStapContainer");
        tester.assertInvisible(PAGE_BODY + "datumKiezenPanel");
        tester.assertContains("Kies uw datum en tijd");
        tester.assertContains("Kies uw trouwambtenaar");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void controlerenPaginaNoemtWatNogIngevuldMoetWorden_enLinktNaarDeJuisteStap() {
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);
        PageParameters params = new PageParameters();
        params.add("dossierId", dossierId.toString());
        zetNavigatieHeaders();
        tester.startPage(ControlerenPage.class, params);

        tester.assertContains("Kies een datum");
        tester.assertContains("Kies een trouwlocatie");
        tester.assertContains("Uw partner moet inloggen met een eigen DigiD.");
        tester.assertContains("Kies allebei welke achternaam jullie willen gaan gebruiken.");
        tester.assertContains("Vul de gegevens van uw getuigen in.");

        zetNavigatieHeaders();
        tester.clickLink(PAGE_BODY + "bevestigForm:nogNietCompleetHint:specifiek:onderdelen:5:link");

        tester.assertRenderedPage(DeGetuigenPage.class);
    }

    private void startPage(UUID dossierId) {
        PageParameters params = new PageParameters();
        params.add("dossierId", dossierId.toString());
        zetNavigatieHeaders();
        tester.startPage(DeDagPage.class, params);
        tester.assertRenderedPage(DeDagPage.class);
    }

    private void klikOp(String linkId) {
        zetNavigatieHeaders();
        tester.clickLink(PAGE_BODY + "kaarten:" + linkId);
    }

    /** Same-origin navigation headers, so the click passes the CSRF check. */
    private void zetNavigatieHeaders() {
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
    }

    /** Dossier van de ingelogde burger (zie {@code @WithMockUser}), zoals de intake het aanmaakt. */
    private UUID maakDossier(CeremonieSoort soort) {
        BurgerServiceNummer ingelogd = new BurgerServiceNummer(
                SecurityContextHolder.getContext().getAuthentication().getName());
        return marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, soort, null, ingelogd));
    }
}
