package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BaliebetalingNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BestandNietToegestaanException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBaliebetalingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBijlageType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.IndienenZonderBetalingNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierBestandDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.OnlineBetalenService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetaalWijze;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetaaloverzichtDto;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.MEDEWERKER)
class BaliebetalingIntegrationTest {

    private static final String RETOUR_URL = "https://verbonden.test/retour";
    private static final CreateBaliebetalingDto BETAALBEWIJS = new CreateBaliebetalingDto("kassabon.pdf",
            "%PDF-1.4 kassabon".getBytes(StandardCharsets.US_ASCII));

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
    void aanvraagAanDeBalieBetaald_legtBetalingEnBetaalbewijsVastEnDientIn() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        Bedrag totaalPrijs = dossierAdministrationService.findDetail(dossierId).totaalPrijs();
        klok.zetOp(LocalDate.of(2026, 12, 15));

        dossierAdministrationService.createBaliebetaling(dossierId, BETAALBEWIJS);

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.status()).isEqualTo(DossierStatus.INGEDIEND);
        assertThat(detail.betalingen()).singleElement().satisfies(betaling -> {
            assertThat(betaling.soort()).isEqualTo(BetaalSoort.REGISTRATIE);
            assertThat(betaling.wijze()).isEqualTo(BetaalWijze.BALIE);
            assertThat(betaling.status()).isEqualTo(BetalingStatus.GELUKT);
            assertThat(betaling.bedrag()).isEqualTo(totaalPrijs);
            assertThat(betaling.afgerondOp()).isEqualTo(LocalDateTime.of(2026, 12, 15, 12, 0));
            assertThat(betaling.betalerBsn()).isNull();
            assertThat(betaling.betalingskenmerk()).isNull();
            assertThat(betaling.betaaldDoor()).isEqualTo("Aan de balie, vastgelegd door medewerker");
        });
        assertThat(detail.bestanden()).singleElement().satisfies(bestand -> {
            assertThat(bestand.bestandsnaam()).isEqualTo("kassabon.pdf");
            assertThat(bestand.bestandType()).isEqualTo(DossierBestandType.PDF);
            assertThat(bestand.bijlageType()).isEqualTo(DossierBijlageType.BETAALBEWIJS);
            assertThat(bestand.toegevoegdDoor()).isEqualTo("medewerker");
        });
        assertThat(onlineBetalenService.findBetaaloverzicht(dossierId))
                .isEqualTo(new BetaaloverzichtDto(totaalPrijs, Bedrag.ZERO, Bedrag.ZERO, Bedrag.ZERO));
    }

    @Test
    void maatwerkBijConcept_wordtAanDeBalieMeebetaald() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Livestream van de ceremonie", Bedrag.of("75.00")));
        Bedrag totaal = dossierAdministrationService.findDetail(dossierId).totaalMetBetaalmutaties();

        dossierAdministrationService.createBaliebetaling(dossierId, BETAALBEWIJS);

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.betalingen()).singleElement()
                .satisfies(betaling -> assertThat(betaling.bedrag()).isEqualTo(totaal));
        assertThat(detail.betaalmutaties()).singleElement()
                .satisfies(mutatie -> assertThat(mutatie.betaald()).isTrue());
    }

    @Test
    void dossierDatGeldKost_kanNietZonderBetalingWordenIngediend() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();

        assertThatThrownBy(() -> dossierAdministrationService.dienIn(dossierId))
                .isInstanceOf(IndienenZonderBetalingNietMogelijkException.class);

        assertThat(dossierAdministrationService.findDetail(dossierId).status()).isEqualTo(DossierStatus.CONCEPT);
    }

    @Test
    void gratisDossier_kanZonderBetalingWordenIngediend() {
        UUID dossierId = testData.maakCompleetDossier();

        dossierAdministrationService.dienIn(dossierId);

        assertThat(dossierAdministrationService.findDetail(dossierId).status()).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    void betaalbewijs_kanNietWordenVerwijderd() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        dossierAdministrationService.createBaliebetaling(dossierId, BETAALBEWIJS);
        ListDossierBestandDto betaalbewijs = dossierAdministrationService.findDetail(dossierId).bestanden().getFirst();

        assertThatThrownBy(() -> dossierAdministrationService.deleteBestand(dossierId, betaalbewijs.id()))
                .isInstanceOf(BestandNietToegestaanException.class);

        assertThat(dossierAdministrationService.findDetail(dossierId).bestanden()).hasSize(1);
    }

    @Test
    void betaalbewijs_komtAlleenViaDeBetalingBijHetDossier() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();

        assertThatThrownBy(() -> dossierAdministrationService.createBestand(dossierId, new CreateDossierBestandDto(
                "kassabon.pdf", DossierBijlageType.BETAALBEWIJS, null, BETAALBEWIJS.betaalbewijs())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void betaalbewijs_isEenPdfOfAfbeelding() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();

        assertThatThrownBy(() -> dossierAdministrationService.createBaliebetaling(dossierId,
                new CreateBaliebetalingDto("kassabon.txt", "betaald".getBytes(StandardCharsets.US_ASCII))))
                .isInstanceOf(BestandNietToegestaanException.class);
        assertThatThrownBy(() -> dossierAdministrationService.createBaliebetaling(dossierId,
                new CreateBaliebetalingDto("kassabon.pdf", new byte[0])))
                .isInstanceOf(BestandNietToegestaanException.class);
        assertThat(dossierAdministrationService.findDetail(dossierId).status()).isEqualTo(DossierStatus.CONCEPT);
    }

    @Test
    void nietCompleetDossier_kanNietAanDeBalieWordenBetaald() {
        UUID dossierId = testData.maakConceptDossier();

        assertThatThrownBy(() -> dossierAdministrationService.createBaliebetaling(dossierId, BETAALBEWIJS))
                .isInstanceOf(BaliebetalingNietMogelijkException.class);
    }

    @Test
    void gratisDossier_kanNietAanDeBalieWordenBetaald() {
        UUID dossierId = testData.maakCompleetDossier();

        assertThatThrownBy(() -> dossierAdministrationService.createBaliebetaling(dossierId, BETAALBEWIJS))
                .isInstanceOf(BaliebetalingNietMogelijkException.class);
    }

    @Test
    void lopendeOnlineBetaling_voorkomtBetalingAanDeBalie() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, RETOUR_URL);

        assertThatThrownBy(() -> dossierAdministrationService.createBaliebetaling(dossierId, BETAALBEWIJS))
                .isInstanceOf(BaliebetalingNietMogelijkException.class);
    }

    @Test
    void ingediendDossier_kanDeAanvraagNietNogmaalsAanDeBalieBetalen() {
        UUID dossierId = ingediendDossier();

        assertThatThrownBy(() -> dossierAdministrationService.createBaliebetaling(dossierId, BETAALBEWIJS))
                .isInstanceOf(BaliebetalingNietMogelijkException.class);
    }

    @Test
    void mutatieAanDeBalieBetaald_isBetaaldEnNietMeerTeBetalen() {
        UUID dossierId = ingediendDossier();
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Trouwboekje Luxe (bijbesteld)", Bedrag.of("25.00")));

        dossierAdministrationService.createBaliebetaling(dossierId, mutatieId,
                new CreateBaliebetalingDto("kassabon.png", new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}));

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.betaalmutaties()).singleElement().satisfies(mutatie -> {
            assertThat(mutatie.betaald()).isTrue();
            assertThat(mutatie.verwijderbaar()).isFalse();
        });
        assertThat(detail.betalingen()).last().satisfies(betaling -> {
            assertThat(betaling.soort()).isEqualTo(BetaalSoort.MUTATIE);
            assertThat(betaling.wijze()).isEqualTo(BetaalWijze.BALIE);
            assertThat(betaling.waarvoor()).isEqualTo("Trouwboekje Luxe (bijbesteld)");
            assertThat(betaling.bedrag()).isEqualTo(Bedrag.of("25.00"));
        });
        assertThat(detail.teVeelBetaald()).isNull();
        assertThat(onlineBetalenService.findTeBetalen(dossierId)).isEmpty();
    }

    @Test
    void betaaldeMutatie_kanNietNogmaalsAanDeBalieWordenBetaald() {
        UUID dossierId = ingediendDossier();
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Internationale akte", Bedrag.of("17.80")));
        dossierAdministrationService.createBaliebetaling(dossierId, mutatieId, BETAALBEWIJS);

        assertThatThrownBy(() -> dossierAdministrationService.createBaliebetaling(dossierId, mutatieId, BETAALBEWIJS))
                .isInstanceOf(BaliebetalingNietMogelijkException.class);
    }

    @Test
    void lopendeOnlineBetalingVoorMutatie_voorkomtBetalingAanDeBalie() {
        UUID dossierId = ingediendDossier();
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Internationale akte", Bedrag.of("17.80")));
        onlineBetalenService.startMutatieBetaling(dossierId, mutatieId, BSN_PARTNER_1, RETOUR_URL);

        assertThatThrownBy(() -> dossierAdministrationService.createBaliebetaling(dossierId, mutatieId, BETAALBEWIJS))
                .isInstanceOf(BaliebetalingNietMogelijkException.class);
    }

    private UUID ingediendDossier() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, RETOUR_URL);
        verwerker.verwerkUitslag(new BetaalUitslagMelding(betaalprovider.laatsteOpdracht().betalingskenmerk(), null, null, BetaalUitslag.GELUKT));
        return dossierId;
    }
}
