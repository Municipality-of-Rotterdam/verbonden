package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierDetailPage;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateNietBeschikbareDagDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveGetuigenDto;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;
import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_2;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;
import static org.assertj.core.api.Assertions.assertThat;

@Transactional
class TijdslotVervallenPageTest extends BaseWicketTest {

    private static final LocalDate VANDAAG = LocalDate.of(2026, 12, 15);
    private static final String MELDING = "De datum en tijd die u koos, zijn niet meer beschikbaar.";
    private static final String MELDING_BEHEER = "De gekozen datum en tijd kunnen niet meer";

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Autowired
    private InstelbareKlok klok;

    @BeforeEach
    void zetKlok() {
        klok.zetOp(VANDAAG);
    }

    @AfterEach
    void zetKlokTerug() {
        klok.zetTerug();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @WithMockUser(username = "999990020", roles = "BURGER")
    void bevestigen_stuurtNaarDeDagstapMetMelding(boolean kostGeld) {
        UUID dossierId = kostGeld ? testData.maakCompleetBetaaldDossier() : testData.maakCompleetDossier();
        sluitDag(locatieId(CeremonieSoort.KLEIN), dossierId);

        bevestig(dossierId);

        tester.assertRenderedPage(DeDagPage.class);
        tester.assertContains(MELDING);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.CONCEPT);
        assertPaginaSerialiseerbaar();
    }

    /** Bij een grote ceremonie staat de kalender op een eigen pagina. */
    @Test
    @WithMockUser(username = "999990020", roles = "BURGER")
    void bevestigenVanEenGroteCeremonie_stuurtNaarDeKalenderMetMelding() {
        long locatieId = locationAdministrationService.findAllLocaties().stream()
                .filter(locatie -> !locatie.vrijeLocatie())
                .map(ListLocatieDto::id)
                .findFirst()
                .orElseThrow();
        UUID dossierId = maakCompleetGrootDossier(locatieId);
        sluitDag(locatieId, dossierId);

        bevestig(dossierId);

        tester.assertRenderedPage(DatumKiezenPage.class);
        tester.assertContains(MELDING);
    }

    @Test
    @WithMockUser(username = "999990020", roles = "BURGER")
    void anderPaarBoektHetTijdslotEerder_toontDeKalenderOpnieuwMetEenmaligeMelding() {
        testData.maakBeschikbaarheidVoorKleinHuwelijk();
        UUID dossierId = testData.maakConceptDossier();
        LocalDateTime slot = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();
        tester.startPage(DeDagPage.class, makeDossierPageParameters(dossierId));
        tester.assertContainsNot(MELDING);
        UUID anderDossier = testData.maakConceptDossier(new BurgerServiceNummer("999990007"));
        marriageIntakeService.slaAfspraakOp(anderDossier, slot.toLocalDate(), slot.toLocalTime());

        tester.getRequest().setHeader("Origin", "http://localhost");
        var form = formTester("datumKiezenForm");
        form.setValue("datePicker", slot.toString());
        form.submit();

        tester.assertRenderedPage(DeDagPage.class);
        tester.assertContains(MELDING);
        assertThat(marriageIntakeService.findDatumTijdHuwelijk(dossierId)).isNull();

        tester.startPage(tester.getLastRenderedPage());
        tester.assertContainsNot(MELDING);
    }

    @Test
    @WithMockUser(username = "medewerker", roles = Roles.BEHEER)
    void beheer_waarschuwtAlleenBijEenVervallenTijdslotVanEenConcept() {
        UUID dossierId = testData.maakCompleetDossier();
        var parameters = makeDossierPageParameters(dossierId);
        tester.startPage(DossierDetailPage.class, parameters);
        tester.assertContainsNot(MELDING_BEHEER);

        sluitDag(locatieId(CeremonieSoort.KLEIN), dossierId);
        tester.startPage(DossierDetailPage.class, parameters);
        tester.assertContains(MELDING_BEHEER);
        tester.assertVisible(pad("indienen"));

        marriageIntakeService.dienIn(dossierId);
        tester.startPage(DossierDetailPage.class, parameters);
        tester.assertContainsNot(MELDING_BEHEER);
    }

    private void bevestig(UUID dossierId) {
        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));
        tester.getRequest().setHeader("Origin", "http://localhost");
        formTester("bevestigForm").submit("bevestigButton");
    }

    private void sluitDag(long locatieId, UUID dossierId) {
        locationAdministrationService.createNietBeschikbareDag(new CreateNietBeschikbareDagDto(locatieId,
                marriageIntakeService.findDatumTijdHuwelijk(dossierId).toLocalDate(), "Gesloten"));
    }

    private long locatieId(CeremonieSoort soort) {
        return marriageIntakeService.findAllMarriageTypes().stream()
                .filter(type -> type.soort() == soort)
                .map(IntakeMarriageTypeDto::locatieId)
                .findFirst()
                .orElseThrow();
    }

    private UUID maakCompleetGrootDossier(long locatieId) {
        for (DayOfWeek dag : DayOfWeek.values()) {
            locationAdministrationService.createBeschikbaarheid(new CreateBeschikbaarheidDto(
                    locatieId, CeremonieSoort.GROOT, dag, LocalTime.of(9, 0), LocalTime.of(12, 0), 60,
                    Bedrag.of("100.00"), VANDAAG.minusMonths(1), VANDAAG.plusYears(2)));
        }
        UUID dossierId = marriageIntakeService.create(new CreateDossierDto(RegistratieType.HUWELIJK,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT), locatieId, BSN_PARTNER_1));
        marriageIntakeService.slaTaalOp(dossierId, CeremonieTaal.NEDERLANDS);
        LocalDateTime slot = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();
        marriageIntakeService.slaAfspraakOp(dossierId, slot.toLocalDate(), slot.toLocalTime());
        marriageIntakeService.acceptInvitation(dossierId, BSN_PARTNER_2);
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 1, "Jansen");
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 2, "Jansen");
        marriageIntakeService.slaGetuigenOp(dossierId, List.of(
                new SaveGetuigenDto(1, "Kwik van Willegenburgh"),
                new SaveGetuigenDto(2, "Kwek van Willegenburgh")));
        marriageIntakeService.slaAantalBezoekersOp(dossierId, 20);
        return dossierId;
    }
}
