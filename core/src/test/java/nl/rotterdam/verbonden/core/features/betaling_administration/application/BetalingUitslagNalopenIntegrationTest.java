package nl.rotterdam.verbonden.core.features.betaling_administration.application;

import nl.rotterdam.verbonden.core.config.OnlineBetalenConfig;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.betaling_administration.domain.BetalingWachtNietOpUitslagException;
import nl.rotterdam.verbonden.core.features.betaling_administration.domain.ListBetalingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.OnlineBetalenService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.TestOnlineBetaalService;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagMelding;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagVerwerker;
import nl.rotterdam.verbonden.core.online_betalen.OnlineBetaalService;
import nl.rotterdam.verbonden.core.online_betalen.OnlineBetalenNietBeschikbaarException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Betalingen die op de uitslag van de betaalprovider wachten: Verbonden vraagt de uitslag zelf op (de geplande
 * taak, of een medewerker met de knop), of een medewerker legt hem vast.
 */
@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.MEDEWERKER)
class BetalingUitslagNalopenIntegrationTest {

    private static final String RETOUR_URL = "https://verbonden.test/retour";
    private static final LocalDateTime GESTART = LocalDateTime.of(2026, 11, 2, 12, 0);

    @Autowired
    private BetalingAdministrationService betalingAdministrationService;

    @Autowired
    private OnlineBetalenService onlineBetalenService;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private BetaalUitslagVerwerker verwerker;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private TestOnlineBetaalService betaalprovider;

    @Autowired
    private OnlineBetalenConfig config;

    @Autowired
    private InstelbareKlok klok;

    @BeforeEach
    void zetKlokVast() {
        klok.zetOp(GESTART);
    }

    @AfterEach
    void opruimen() {
        betaalprovider.reset();
        klok.zetTerug();
    }

    @Test
    void taak_vraagtUitslagOpNaDeWachttijdEnDientHetDossierIn() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);
        betaalprovider.kentUitslag(kenmerk, BetaalUitslag.GELUKT);
        klok.zetOp(GESTART.plus(config.getUitslagOpvragenNa()).plusMinutes(1));

        int afgerond = betalingAdministrationService.vraagWachtendeUitslagenOp();

        assertThat(afgerond).isEqualTo(1);
        assertThat(betaalprovider.opgevraagd()).contains(kenmerk);
        assertThat(status(dossierId)).isEqualTo(BetalingStatus.GELUKT);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
        assertThat(betaling(dossierId).uitslagVastgelegdDoor()).isNull();
    }

    @Test
    void taak_mislukteUitslag_paarKanOpnieuwBetalen() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);
        betaalprovider.kentUitslag(kenmerk, BetaalUitslag.MISLUKT);
        klok.zetOp(GESTART.plus(config.getUitslagOpvragenNa()).plusMinutes(1));

        betalingAdministrationService.vraagWachtendeUitslagenOp();

        assertThat(status(dossierId)).isEqualTo(BetalingStatus.MISLUKT);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.CONCEPT);
        startBetaling(dossierId);
    }

    @Test
    void taak_vraagtNietsOpVoorDeWachttijd() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);
        betaalprovider.kentUitslag(kenmerk, BetaalUitslag.GELUKT);
        klok.zetOp(GESTART.plus(config.getUitslagOpvragenNa()).minusMinutes(1));

        betalingAdministrationService.vraagWachtendeUitslagenOp();

        assertThat(betaalprovider.opgevraagd()).doesNotContain(kenmerk);
        assertThat(status(dossierId)).isEqualTo(BetalingStatus.GESTART);
    }

    @Test
    void taak_betaalproviderKentNogGeenUitslag_betalingBlijftWachten() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);
        klok.zetOp(GESTART.plus(config.getUitslagOpvragenNa()).plusMinutes(1));

        int afgerond = betalingAdministrationService.vraagWachtendeUitslagenOp();

        assertThat(afgerond).isZero();
        assertThat(betaalprovider.opgevraagd()).contains(kenmerk);
        assertThat(status(dossierId)).isEqualTo(BetalingStatus.GESTART);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.CONCEPT);
    }

    @Test
    void taak_foutBijEenBetaling_houdtDeAndereNietTegen() {
        UUID dossierId = ingediendDossier();
        String eerste = startMutatieBetaling(dossierId, "Trouwboekje Luxe (bijbesteld)");
        String tweede = startMutatieBetaling(dossierId, "Internationale akte");
        betaalprovider.zetNietBereikbaarBijOpvragen(eerste);
        betaalprovider.kentUitslag(tweede, BetaalUitslag.GELUKT);
        klok.zetOp(GESTART.plus(config.getUitslagOpvragenNa()).plusMinutes(1));

        int afgerond = betalingAdministrationService.vraagWachtendeUitslagenOp();

        assertThat(afgerond).isEqualTo(1);
        assertThat(betaalprovider.opgevraagd()).containsSubsequence(eerste, tweede);
        assertThat(onlineBetalenService.findTeBetalen(dossierId))
                .singleElement()
                .satisfies(teBetalen -> {
                    assertThat(teBetalen.omschrijving()).isEqualTo("Trouwboekje Luxe (bijbesteld)");
                    assertThat(teBetalen.inBehandeling()).isTrue();
                });
    }

    /** Een melding van de betaalprovider die intussen binnenkwam, wint: er wordt niets meer opgevraagd. */
    @Test
    void taak_afgerondeBetalingWordtNietOpgevraagd() {
        UUID dossierId = ingediendDossier();
        String kenmerk = betaalprovider.laatsteOpdracht().betalingskenmerk();
        klok.zetOp(GESTART.plus(config.getUitslagOpvragenNa()).plusMinutes(1));

        betalingAdministrationService.vraagWachtendeUitslagenOp();

        assertThat(betaalprovider.opgevraagd()).doesNotContain(kenmerk);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    void knop_vraagtDeUitslagMeteenOp() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);
        betaalprovider.kentUitslag(kenmerk, BetaalUitslag.GELUKT);

        BetalingStatus stand = betalingAdministrationService.vraagUitslagOp(dossierId, kenmerk);

        assertThat(stand).isEqualTo(BetalingStatus.GELUKT);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    void knop_betaalproviderKentNogGeenUitslag() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);

        BetalingStatus stand = betalingAdministrationService.vraagUitslagOp(dossierId, kenmerk);

        assertThat(stand).isEqualTo(BetalingStatus.GESTART);
        assertThat(betaalprovider.opgevraagd()).containsExactly(kenmerk);
    }

    @Test
    void knop_betaalproviderNietBereikbaar() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);
        betaalprovider.zetNietBereikbaarBijOpvragen(kenmerk);

        assertThatThrownBy(() -> betalingAdministrationService.vraagUitslagOp(dossierId, kenmerk))
                .isInstanceOf(OnlineBetalenNietBeschikbaarException.class);
        assertThat(status(dossierId)).isEqualTo(BetalingStatus.GESTART);
    }

    @Test
    void knop_betalingVanEenAnderDossier_wordtGeweigerd() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);
        UUID anderDossier = UUID.randomUUID();

        assertThatThrownBy(() -> betalingAdministrationService.vraagUitslagOp(anderDossier, kenmerk))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> betalingAdministrationService.legUitslagVast(anderDossier, kenmerk,
                BetaalUitslag.GELUKT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(betaalprovider.opgevraagd()).isEmpty();
        assertThat(status(dossierId)).isEqualTo(BetalingStatus.GESTART);
    }

    @Test
    void handmatigGelukt_dientHetDossierInEnLegtDeMedewerkerVast() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);

        betalingAdministrationService.legUitslagVast(dossierId, kenmerk, BetaalUitslag.GELUKT);

        assertThat(status(dossierId)).isEqualTo(BetalingStatus.GELUKT);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
        ListBetalingDto betaling = betaling(dossierId);
        assertThat(betaling.uitslagVastgelegdDoor()).isEqualTo("medewerker");
        assertThat(betaling.afgerondOp()).isEqualTo(GESTART);
    }

    @Test
    void handmatigMislukt_paarKanOpnieuwBetalen() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        String kenmerk = startBetaling(dossierId);

        betalingAdministrationService.legUitslagVast(dossierId, kenmerk, BetaalUitslag.MISLUKT);

        assertThat(status(dossierId)).isEqualTo(BetalingStatus.MISLUKT);
        assertThat(betaling(dossierId).uitslagVastgelegdDoor()).isEqualTo("medewerker");
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.CONCEPT);
        startBetaling(dossierId);
    }

    /** Een uitslag van de betaalprovider kan een medewerker niet meer overschrijven. */
    @Test
    void handmatigVastleggen_vanEenAfgerondeBetaling_wordtGeweigerd() {
        UUID dossierId = ingediendDossier();
        String kenmerk = betaalprovider.laatsteOpdracht().betalingskenmerk();

        assertThatThrownBy(() -> betalingAdministrationService.legUitslagVast(dossierId, kenmerk,
                BetaalUitslag.MISLUKT))
                .isInstanceOf(BetalingWachtNietOpUitslagException.class);
        assertThat(status(dossierId)).isEqualTo(BetalingStatus.GELUKT);
        assertThat(betaling(dossierId).uitslagVastgelegdDoor()).isNull();
    }

    /** Een adapter die het opvragen niet implementeert, blijft werken: hij kent geen uitslag. */
    @Test
    void adapterZonderOpvragen_kentGeenUitslag() {
        OnlineBetaalService adapter = opdracht -> null;

        assertThat(adapter.vraagUitslagOp("1234567890123456", "extern")).isEmpty();
    }

    private String startBetaling(UUID dossierId) {
        onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, RETOUR_URL);
        return betaalprovider.laatsteOpdracht().betalingskenmerk();
    }

    private String startMutatieBetaling(UUID dossierId, String omschrijving) {
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto(omschrijving, Bedrag.of("25.00")));
        onlineBetalenService.startMutatieBetaling(dossierId, mutatieId, BSN_PARTNER_1, RETOUR_URL);
        return betaalprovider.laatsteOpdracht().betalingskenmerk();
    }

    private UUID ingediendDossier() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        verwerker.verwerkUitslag(new BetaalUitslagMelding(startBetaling(dossierId), null, null, BetaalUitslag.GELUKT));
        return dossierId;
    }

    private BetalingStatus status(UUID dossierId) {
        return betaling(dossierId).status();
    }

    /** De laatste betaalpoging van het dossier. */
    private ListBetalingDto betaling(UUID dossierId) {
        return betalingAdministrationService.findByDossierId(dossierId).getLast();
    }
}
