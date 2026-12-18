package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;
import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_2;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Na het inloggen komt de burger op de startpagina, zonder dossier in de URL. Heeft de burger al een aanvraag, dan
 * gaat hij of zij door naar de eerste stap die in de voortgangslijst nog niet is afgerond.
 */
@Transactional
class StartpaginaNaarEersteOpenStapTest extends BaseWicketTest {

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Test
    @WithMockUser(username = "999990020")
    void zonderDossierBlijftDeBurgerOpDeStartpagina() {
        tester.startPage(MarriageIntakePage.class);

        tester.assertRenderedPage(MarriageIntakePage.class);
    }

    @Test
    @WithMockUser(username = "999990020")
    void naDeEersteStapGaatDeBurgerNaarDeDag() {
        UUID dossierId = testData.maakConceptDossier();

        tester.startPage(MarriageIntakePage.class);

        tester.assertRenderedPage(DeDagPage.class);
        assertThat(tester.getLastRenderedPage().getPageParameters())
                .isEqualTo(makeDossierPageParameters(dossierId));
    }

    @Test
    @WithMockUser(username = "999990020")
    void conceptZonderGetuigenGaatNaarDeGetuigen() {
        UUID dossierId = maakDossierTotEnMetDeAchternamen();

        tester.startPage(MarriageIntakePage.class);

        tester.assertRenderedPage(DeGetuigenPage.class);
        assertThat(tester.getLastRenderedPage().getPageParameters())
                .isEqualTo(makeDossierPageParameters(dossierId));
    }

    /**
     * De partner die de uitnodiging accepteerde, volgt dezelfde voortgang: hier ontbreken de achternamen nog.
     */
    @Test
    @WithMockUser(username = "999990032")
    void partnerDieDeUitnodigingAccepteerdeGaatNaarDeOntbrekendeAchternamen() {
        testData.maakBeschikbaarheidVoorKleinHuwelijk();
        UUID dossierId = testData.maakConceptDossier(BSN_PARTNER_1);
        LocalDateTime slot = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();
        marriageIntakeService.slaAfspraakOp(dossierId, slot.toLocalDate(), slot.toLocalTime());
        marriageIntakeService.acceptInvitation(dossierId, BSN_PARTNER_2);

        tester.startPage(MarriageIntakePage.class);

        tester.assertRenderedPage(JullieGegevensPage.class);
    }

    /**
     * Net als in de voortgangslijst telt de stap Extra's pas als afgerond als de burger hem heeft doorlopen.
     */
    @Test
    @WithMockUser(username = "999990020")
    void compleetMaarExtrasNietDoorlopenGaatNaarExtras() {
        testData.maakCompleetDossier();

        tester.startPage(MarriageIntakePage.class);

        tester.assertRenderedPage(ExtrasPage.class);
    }

    @Test
    @WithMockUser(username = "999990020")
    void allesCompleetMaarNietIngediendGaatNaarControleren() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.markeerExtrasDoorlopen(dossierId);

        tester.startPage(MarriageIntakePage.class);

        tester.assertRenderedPage(ControlerenPage.class);
    }

    @Test
    @WithMockUser(username = "999990020")
    void ingediendGaatNaarDeStatuspagina() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.markeerExtrasDoorlopen(dossierId);
        marriageIntakeService.dienIn(dossierId);

        tester.startPage(MarriageIntakePage.class);

        tester.assertRenderedPage(AanvraagStatusPage.class);
    }

    /**
     * Via de stap 'Mijn dag' in de voortgangslijst of 'Vorige stap' staat het dossier in de URL: dan kiest de
     * burger de startpagina bewust en blijft hij of zij daar.
     */
    @Test
    @WithMockUser(username = "999990020")
    void startpaginaMetHetDossierInDeUrlBlijftBereikbaar() {
        UUID dossierId = maakDossierTotEnMetDeAchternamen();

        tester.startPage(MarriageIntakePage.class, makeDossierPageParameters(dossierId));

        tester.assertRenderedPage(MarriageIntakePage.class);
    }

    private UUID maakDossierTotEnMetDeAchternamen() {
        testData.maakBeschikbaarheidVoorKleinHuwelijk();
        UUID dossierId = testData.maakConceptDossier(BSN_PARTNER_1);
        LocalDateTime slot = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();
        marriageIntakeService.slaAfspraakOp(dossierId, slot.toLocalDate(), slot.toLocalTime());
        marriageIntakeService.acceptInvitation(dossierId, BSN_PARTNER_2);
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 1, "Jansen");
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 2, "Jansen");
        return dossierId;
    }
}
