package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.betaling_administration.domain.ListBetalingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BetaalmutatieNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.IndienenZonderBetalingNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.OnlineBetalenService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.TestOnlineBetaalService;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import nl.rotterdam.verbonden.core.online_betalen.BetaalSoort;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagMelding;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagVerwerker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.MEDEWERKER)
class BetaalmutatieBeheerIntegrationTest {

    private static final String RETOUR_URL = "https://verbonden.test/retour";
    private static final CreateBetaalmutatieDto MAATWERK =
            new CreateBetaalmutatieDto("Livestream van de ceremonie", Bedrag.of("75.00"));

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private OnlineBetalenService onlineBetalenService;

    @Autowired
    private BetaalUitslagVerwerker verwerker;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private TestOnlineBetaalService betaalprovider;

    @Autowired
    private InstelbareKlok klok;

    @AfterEach
    void opruimen() {
        betaalprovider.reset();
        klok.zetTerug();
    }

    @Test
    void detail_toontBetalingenEnBetaalmutaties() {
        UUID dossierId = ingediendDossier();
        klok.zetOp(LocalDate.of(2026, 11, 2));
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("  Trouwboekje Luxe (bijbesteld) ", Bedrag.of("25.00")));

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);

        assertThat(detail.betalingen()).singleElement().satisfies(betaling -> {
            assertThat(betaling.soort()).isEqualTo(BetaalSoort.REGISTRATIE);
            assertThat(betaling.waarvoor()).isEqualTo("Aanvraag");
            assertThat(betaling.status()).isEqualTo(BetalingStatus.GELUKT);
            assertThat(betaling.betalerBsn()).isEqualTo(BSN_PARTNER_1);
            assertThat(betaling.afgerondOp()).isNotNull();
        });
        assertThat(detail.betaalmutaties()).containsExactly(new ListBetaalmutatieDto(mutatieId,
                "Trouwboekje Luxe (bijbesteld)", Bedrag.of("25.00"), false, Bedrag.ZERO, Bedrag.of("25.00"), true,
                false, "medewerker",
                LocalDateTime.of(2026, 11, 2, 12, 0)));
    }

    /** Een handmatige mutatie komt bovenop de totaalprijs; dat is niet te veel betaald. */
    @Test
    void handmatigeMutatie_geenWaarschuwingTeVeelBetaald() {
        UUID dossierId = ingediendDossier();
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Trouwboekje Luxe (bijbesteld)", Bedrag.of("25.00")));
        assertThat(dossierAdministrationService.findDetail(dossierId).teVeelBetaald()).isNull();

        onlineBetalenService.startMutatieBetaling(dossierId, mutatieId, BSN_PARTNER_1, RETOUR_URL);
        verwerker.verwerkUitslag(new BetaalUitslagMelding(betaalprovider.laatsteOpdracht().betalingskenmerk(), null, null, BetaalUitslag.GELUKT));

        assertThat(dossierAdministrationService.findDetail(dossierId).teVeelBetaald()).isNull();
    }

    /**
     * Handmatige mutaties tellen mee in het totaal, betaald of niet; een verwijderde mutatie niet. Zo past het totaal
     * bij wat er betaald is en nog openstaat.
     */
    @Test
    void handmatigeMutaties_tellenMeeInHetTotaal() {
        UUID dossierId = ingediendDossier();
        Bedrag totaalPrijs = dossierAdministrationService.findDetail(dossierId).totaalPrijs();
        long betaald = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Trouwboekje Luxe (bijbesteld)", Bedrag.of("25.00")));
        onlineBetalenService.startMutatieBetaling(dossierId, betaald, BSN_PARTNER_1, RETOUR_URL);
        verwerker.verwerkUitslag(new BetaalUitslagMelding(betaalprovider.laatsteOpdracht().betalingskenmerk(), null, null, BetaalUitslag.GELUKT));
        dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Extra kopie akte", Bedrag.of("0.60")));
        long vergissing = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Vergissing", Bedrag.of("10.00")));
        dossierAdministrationService.deleteBetaalmutatie(dossierId, vergissing);

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);

        assertThat(detail.totaalPrijs()).isEqualTo(totaalPrijs);
        assertThat(detail.handmatigeBetaalmutaties()).isEqualTo(Bedrag.of("25.60"));
        assertThat(detail.totaalMetBetaalmutaties()).isEqualTo(totaalPrijs.plus(Bedrag.of("25.60")));
        assertThat(detail.teVeelBetaald()).isNull();
    }

    @Test
    void zonderMutaties_isHetTotaalDeTotaalprijs() {
        UUID dossierId = ingediendDossier();

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);

        assertThat(detail.handmatigeBetaalmutaties()).isEqualTo(Bedrag.ZERO);
        assertThat(detail.totaalMetBetaalmutaties()).isEqualTo(detail.totaalPrijs());
    }

    @Test
    void betaaldeMutatie_isBetaaldEnNietMeerVerwijderbaar() {
        UUID dossierId = ingediendDossier();
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Internationale akte", Bedrag.of("17.80")));
        onlineBetalenService.startMutatieBetaling(dossierId, mutatieId, BSN_PARTNER_1, RETOUR_URL);
        verwerker.verwerkUitslag(new BetaalUitslagMelding(betaalprovider.laatsteOpdracht().betalingskenmerk(), null, null, BetaalUitslag.GELUKT));

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);

        assertThat(detail.betaalmutaties()).singleElement().satisfies(mutatie -> {
            assertThat(mutatie.betaald()).isTrue();
            assertThat(mutatie.verwijderbaar()).isFalse();
        });
        assertThat(detail.betalingen()).extracting(ListBetalingDto::waarvoor)
                .containsExactly("Aanvraag", "Internationale akte");
        assertThatThrownBy(() -> dossierAdministrationService.deleteBetaalmutatie(dossierId, mutatieId))
                .isInstanceOf(BetaalmutatieNietMogelijkException.class);
    }

    @Test
    void mutatieZonderBetaling_magWeg() {
        UUID dossierId = ingediendDossier();
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Vergissing", Bedrag.of("10.00")));

        dossierAdministrationService.deleteBetaalmutatie(dossierId, mutatieId);

        assertThat(dossierAdministrationService.findDetail(dossierId).betaalmutaties()).isEmpty();
        assertThat(onlineBetalenService.findTeBetalen(dossierId)).isEmpty();
    }

    @Test
    void incompleetConcept_maatwerkKanErbijEnWeerWeg() {
        UUID dossierId = testData.maakConceptDossier();
        assertThat(dossierAdministrationService.findDetail(dossierId).compleet()).isFalse();

        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId, MAATWERK);

        assertThat(dossierAdministrationService.findDetail(dossierId).betaalmutaties()).singleElement()
                .satisfies(mutatie -> {
                    assertThat(mutatie.teBetalen()).isEqualTo(MAATWERK.bedrag());
                    assertThat(mutatie.verwijderbaar()).isTrue();
                });
        // Het paar betaalt het mee met de aanvraag, niet los
        assertThat(onlineBetalenService.findTeBetalen(dossierId)).isEmpty();

        dossierAdministrationService.deleteBetaalmutatie(dossierId, mutatieId);
        assertThat(dossierAdministrationService.findDetail(dossierId).betaalmutaties()).isEmpty();
    }

    @Test
    void maatwerkBijConcept_wordtMeebetaaldMetDeAanvraag() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        Bedrag totaal = dossierAdministrationService.findDetail(dossierId).totaalPrijs().plus(MAATWERK.bedrag());
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId, MAATWERK);

        betaalAanvraag(dossierId);

        assertThat(betaalprovider.laatsteOpdracht().bedrag()).isEqualTo(totaal);
        assertThat(onlineBetalenService.findTeBetalen(dossierId)).isEmpty();
        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.status()).isEqualTo(DossierStatus.INGEDIEND);
        assertThat(detail.teVeelBetaald()).isNull();
        assertThat(detail.betaalmutaties()).singleElement().satisfies(mutatie -> {
            assertThat(mutatie.betaald()).isTrue();
            assertThat(mutatie.verrekend()).isEqualTo(Bedrag.ZERO);
            assertThat(mutatie.verwijderbaar()).isFalse();
        });
        assertThatThrownBy(() -> dossierAdministrationService.deleteBetaalmutatie(dossierId, mutatieId))
                .isInstanceOf(BetaalmutatieNietMogelijkException.class);
    }

    @Test
    void maatwerkNaHetIndienen_betaaltHetPaarApartNaastHetBetaaldeMaatwerk() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        dossierAdministrationService.createBetaalmutatie(dossierId, MAATWERK);
        betaalAanvraag(dossierId);

        long later = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Extra kopie akte", Bedrag.of("10.00")));

        assertThat(onlineBetalenService.findTeBetalen(dossierId)).singleElement().satisfies(teBetalen -> {
            assertThat(teBetalen.betaalmutatieId()).isEqualTo(later);
            assertThat(teBetalen.bedrag()).isEqualTo(Bedrag.of("10.00"));
        });
    }

    @Test
    void gratisDossierMetMaatwerk_moetEerstWordenBetaald() {
        UUID dossierId = testData.maakCompleetDossier();
        dossierAdministrationService.createBetaalmutatie(dossierId, MAATWERK);

        assertThatThrownBy(() -> dossierAdministrationService.dienIn(dossierId))
                .isInstanceOf(IndienenZonderBetalingNietMogelijkException.class);
        onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, RETOUR_URL);

        assertThat(betaalprovider.laatsteOpdracht().bedrag()).isEqualTo(MAATWERK.bedrag());
    }

    @Test
    void maatwerk_ligtVastZolangDeBetalingVanDeAanvraagLoopt() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId, MAATWERK);
        onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, RETOUR_URL);

        assertThat(dossierAdministrationService.findDetail(dossierId).betaalmutaties())
                .noneMatch(ListBetaalmutatieDto::verwijderbaar);
        assertThatThrownBy(() -> dossierAdministrationService.createBetaalmutatie(dossierId, MAATWERK))
                .isInstanceOf(BetaalmutatieNietMogelijkException.class);
        assertThatThrownBy(() -> dossierAdministrationService.deleteBetaalmutatie(dossierId, mutatieId))
                .isInstanceOf(BetaalmutatieNietMogelijkException.class);

        verwerker.verwerkUitslag(new BetaalUitslagMelding(betaalprovider.laatsteOpdracht().betalingskenmerk(), null,
                null, BetaalUitslag.MISLUKT));
        dossierAdministrationService.deleteBetaalmutatie(dossierId, mutatieId);
        assertThat(dossierAdministrationService.findDetail(dossierId).betaalmutaties()).isEmpty();
    }

    @Test
    void ongeldigeMutatie_wordtGeweigerd() {
        UUID dossierId = ingediendDossier();

        assertThatThrownBy(() -> dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Gratis", Bedrag.ZERO)))
                .isInstanceOf(BetaalmutatieNietMogelijkException.class);
        assertThatThrownBy(() -> dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("  ", Bedrag.of("5.00"))))
                .isInstanceOf(BetaalmutatieNietMogelijkException.class);
        assertThatThrownBy(() -> dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("x".repeat(101), Bedrag.of("5.00"))))
                .isInstanceOf(BetaalmutatieNietMogelijkException.class);
        assertThatThrownBy(() -> dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Te groot voor de kolom", Bedrag.of("100000000.00"))))
                .isInstanceOf(BetaalmutatieNietMogelijkException.class)
                .hasMessage("Het bedrag mag hoogstens € 99.999.999,99 zijn.");
    }

    private UUID ingediendDossier() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        betaalAanvraag(dossierId);
        return dossierId;
    }

    private void betaalAanvraag(UUID dossierId) {
        onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, RETOUR_URL);
        verwerker.verwerkUitslag(new BetaalUitslagMelding(betaalprovider.laatsteOpdracht().betalingskenmerk(), null,
                null, BetaalUitslag.GELUKT));
    }
}
