package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateNietBeschikbareDagDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingLooptAlException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TijdslotNietBeschikbaarException;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.TestOnlineBetaalService;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagMelding;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagVerwerker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * De burger kan alleen indienen of betalen als de gekozen datum en tijd nog kunnen, ook als het dossier niets kost.
 */
@VerbondenIntegrationTest
@Transactional
class TijdslotControleIntegrationTest {

    private static final String RETOUR_URL = "https://verbonden.test/retour";
    private static final LocalDate VANDAAG = LocalDate.of(2026, 12, 15);

    @Autowired
    private OnlineBetalenService onlineBetalenService;

    @Autowired
    private BetaalUitslagVerwerker verwerker;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private TestOnlineBetaalService betaalprovider;

    @Autowired
    private InstelbareKlok klok;

    @BeforeEach
    void zetKlok() {
        klok.zetOp(VANDAAG);
    }

    @AfterEach
    void zetTerug() {
        klok.zetTerug();
        betaalprovider.reset();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void dagIsIntussenGesloten_paarKanNietIndienenOfBetalen(boolean kostGeld) {
        UUID dossierId = maakDossier(kostGeld);
        assertThat(marriageIntakeService.isTijdslotVervallen(dossierId)).isFalse();

        sluitDag(dossierId);

        assertGeweigerd(dossierId);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void datumIsVoorbij_paarKanNietIndienenOfBetalen(boolean kostGeld) {
        UUID dossierId = maakDossier(kostGeld);

        // Om 12.00 uur: de tijdsloten van die dag beginnen tussen 9.00 en 10.00 uur
        klok.zetOp(ceremonieDatum(dossierId));

        assertGeweigerd(dossierId);
    }

    /** Het paar koos de datum op tijd; de termijn van de kalender mag dan niet alsnog tegen het paar werken. */
    @ParameterizedTest
    @ValueSource(ints = {1, 27})
    void datumValtIntussenVoorDePlanningsperiode_paarKanNogIndienen(int dagenLater) {
        UUID dossierId = maakDossier(false);

        klok.zetOp(VANDAAG.plusDays(dagenLater));
        onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, RETOUR_URL);

        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    void nieuweDatumGekozen_paarKanWeerBetalen() {
        UUID dossierId = maakDossier(true);
        sluitDag(dossierId);
        var slot = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();

        marriageIntakeService.slaAfspraakOp(dossierId, slot.toLocalDate(), slot.toLocalTime());
        onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, RETOUR_URL);

        assertThat(betaalprovider.opdrachten()).hasSize(1);
    }

    /** Het geld is dan binnen: de medewerker lost het op met het paar. */
    @Test
    void dagSluitTijdensDeBetaling_dossierWordtNaDeBetalingTochIngediend() {
        UUID dossierId = maakDossier(true);
        onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, RETOUR_URL);
        sluitDag(dossierId);

        // Een tweede poging wacht op de uitslag van de eerste, en krijgt niet de melding over de datum
        assertThatThrownBy(() -> onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, RETOUR_URL))
                .isInstanceOf(BetalingLooptAlException.class);
        verwerker.verwerkUitslag(new BetaalUitslagMelding(
                betaalprovider.laatsteOpdracht().betalingskenmerk(), null, null, BetaalUitslag.GELUKT));

        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    @WithMockUser(username = "medewerker", roles = Roles.MEDEWERKER)
    void medewerkerKanEenGratisDossierTochIndienen() {
        UUID dossierId = maakDossier(false);
        sluitDag(dossierId);
        assertThat(dossierAdministrationService.isTijdslotVervallen(dossierId)).isTrue();

        dossierAdministrationService.dienIn(dossierId);

        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    void zonderAfspraak_isErGeenTijdslotVervallen() {
        assertThat(marriageIntakeService.isTijdslotVervallen(testData.maakConceptDossier())).isFalse();
    }

    private void assertGeweigerd(UUID dossierId) {
        assertThat(marriageIntakeService.isTijdslotVervallen(dossierId)).isTrue();
        assertThatThrownBy(() -> onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, RETOUR_URL))
                .isInstanceOf(TijdslotNietBeschikbaarException.class);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.CONCEPT);
        assertThat(betaalprovider.opdrachten()).isEmpty();
    }

    private UUID maakDossier(boolean kostGeld) {
        return kostGeld ? testData.maakCompleetBetaaldDossier() : testData.maakCompleetDossier();
    }

    private LocalDate ceremonieDatum(UUID dossierId) {
        return marriageIntakeService.findDatumTijdHuwelijk(dossierId).toLocalDate();
    }

    private void sluitDag(UUID dossierId) {
        long locatieId = marriageIntakeService.findAllMarriageTypes().stream()
                .filter(type -> type.soort() == CeremonieSoort.KLEIN)
                .map(IntakeMarriageTypeDto::locatieId)
                .findFirst()
                .orElseThrow();
        locationAdministrationService.createNietBeschikbareDag(
                new CreateNietBeschikbareDagDto(locatieId, ceremonieDatum(dossierId), "Gesloten"));
    }
}
