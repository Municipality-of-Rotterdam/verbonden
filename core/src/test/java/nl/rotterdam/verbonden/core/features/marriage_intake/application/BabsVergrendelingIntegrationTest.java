package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeExtrasDto;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.application.MarriageTypeAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ChangeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.application.TrouwboekjeAdministrationService;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.ChangeTrouwboekjeDto;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.CreateTrouwboekjeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.*;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.TestOnlineBetaalService;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagMelding;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagVerwerker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static org.assertj.core.api.Assertions.*;

@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class BabsVergrendelingIntegrationTest {
    @Autowired private MarriageIntakeService intake;
    @Autowired private BabsKeuzeService babs;
    @Autowired private DossierAdministrationService administratie;
    @Autowired private OnlineBetalenService betalen;
    @Autowired private BetaalUitslagVerwerker verwerker;
    @Autowired private CompleetDossierTestData testData;
    @Autowired private TestOnlineBetaalService provider;
    @Autowired private InstelbareKlok klok;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private LocationAdministrationService locaties;
    @Autowired private MarriageTypeAdministrationService huwelijkstypen;
    @Autowired private TrouwboekjeAdministrationService trouwboekjes;
    private UUID dossier;
    private long locatieId;
    private List<Long> toegevoegdeBeschikbaarheden = List.of();
    private ChangeMarriageTypeDto oorspronkelijkType;
    private Long boekjeId;

    @AfterEach
    void opruimen() {
        klok.zetTerug();
        provider.reset();
        if (dossier != null && !TestTransaction.isActive()) {
            new TransactionTemplate(transactions).executeWithoutResult(s -> {
                intake.delete(dossier);
                toegevoegdeBeschikbaarheden.forEach(locaties::deleteBeschikbaarheid);
                if (oorspronkelijkType != null) huwelijkstypen.update(oorspronkelijkType);
                if (boekjeId != null) trouwboekjes.delete(boekjeId);
            });
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void ceremoniewijzigingWachtOpVoorkeurEnWistDezeDaarna(boolean beheer) throws Exception {
        dossier = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null, null));
        TestTransaction.flagForCommit();
        TestTransaction.end();
        CountDownLatch voorkeurGewijzigd = new CountDownLatch(1);
        CountDownLatch laatLos = new CountDownLatch(1);
        CountDownLatch wijzigenGestart = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Future<?> voorkeur = pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(s -> {
                babs.wijzigAlsMedewerker(dossier, new ChangeBabsVoorkeurenDto(true, List.of()));
                voorkeurGewijzigd.countDown();
                await(laatLos);
            }));
            assertThat(voorkeurGewijzigd.await(10, TimeUnit.SECONDS)).isTrue();
            Future<?> ceremonie = pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(s -> {
                wijzigenGestart.countDown();
                if (beheer) {
                    administratie.updateCeremonie(dossier, new ChangeCeremonieDto(RegistratieType.HUWELIJK,
                            CeremonieSoort.KLEIN, CeremonieTaal.NEDERLANDS, 4));
                } else {
                    intake.updateIntake(dossier, new ChangeIntakeDto(RegistratieType.HUWELIJK, CeremonieSoort.KLEIN, null));
                }
            }));
            assertThat(wijzigenGestart.await(10, TimeUnit.SECONDS)).isTrue();
            assertThatThrownBy(() -> ceremonie.get(300, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            laatLos.countDown();
            voorkeur.get(10, TimeUnit.SECONDS);
            ceremonie.get(10, TimeUnit.SECONDS);
            assertThat(babs.vindVoorkeuren(dossier).eigen()).isNull();
            assertThat(babs.vindVoorkeuren(dossier).versie()).isEqualTo(2);
            assertThat(intake.findByDossierId(dossier).ceremonieSoort()).isEqualTo(CeremonieSoort.KLEIN);
        } finally {
            laatLos.countDown();
        }
    }

    @Test
    void voorkeurWachtOpKleineCeremonieEnWordtGeweigerd() throws Exception {
        dossier = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null, BSN_PARTNER_1));
        TestTransaction.flagForCommit();
        TestTransaction.end();
        CountDownLatch gewijzigd = new CountDownLatch(1);
        CountDownLatch laatLos = new CountDownLatch(1);
        CountDownLatch voorkeurGestart = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Future<?> ceremonie = pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(s -> {
                intake.updateIntake(dossier, new ChangeIntakeDto(RegistratieType.HUWELIJK, CeremonieSoort.KLEIN, null));
                gewijzigd.countDown();
                await(laatLos);
            }));
            assertThat(gewijzigd.await(10, TimeUnit.SECONDS)).isTrue();
            Future<?> voorkeur = pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(s -> {
                voorkeurGestart.countDown();
                babs.wijzigAlsBurger(dossier, BSN_PARTNER_1, new ChangeBabsVoorkeurenDto(true, List.of()));
            }));
            assertThat(voorkeurGestart.await(10, TimeUnit.SECONDS)).isTrue();
            assertThatThrownBy(() -> voorkeur.get(300, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            laatLos.countDown();
            ceremonie.get(10, TimeUnit.SECONDS);
            assertThatThrownBy(() -> voorkeur.get(10, TimeUnit.SECONDS)).hasCauseInstanceOf(IllegalArgumentException.class);
            assertThat(babs.vindVoorkeuren(dossier).eigen()).isNull();
        } finally {
            laatLos.countDown();
        }
    }

    @Test
    void betaalcallbackVerversAlGeladenDossierEnMailtNieuweVoorkeur() throws Exception {
        klok.zetOp(LocalDate.of(2026, 10, 26));
        maakBetaaldDossier();
        intake.updateIntake(dossier, new ChangeIntakeDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, locatieId));
        intake.slaAantalBezoekersOp(dossier, 6);
        intake.slaGetuigenOp(dossier, List.of(new SaveGetuigenDto(1, "Getuige Een"),
                new SaveGetuigenDto(2, "Getuige Twee"), new SaveGetuigenDto(3, "Getuige Drie"),
                new SaveGetuigenDto(4, "Getuige Vier")));
        long versie = intake.findPartnerGegevens(dossier).getFirst().versie();
        intake.slaContactGegevensOp(dossier, 1, versie, null, new Emailadres("partner@example.com"));
        betalen.startBetaling(dossier, BSN_PARTNER_1, "https://example.org/retour");
        String kenmerk = provider.laatsteOpdracht().betalingskenmerk();
        TestTransaction.flagForCommit();
        TestTransaction.end();
        CountDownLatch geladen = new CountDownLatch(1);
        CountDownLatch hervat = new CountDownLatch(1);
        try (var pool = Executors.newSingleThreadExecutor()) {
            Future<?> callback = pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(s -> {
                assertThat(intake.findByDossierId(dossier).babsVoorkeuren().eigen()).isNull();
                geladen.countDown();
                await(hervat);
                verwerker.verwerkUitslag(new BetaalUitslagMelding(kenmerk, null, null, BetaalUitslag.GELUKT));
            }));
            assertThat(geladen.await(10, TimeUnit.SECONDS)).isTrue();
            babs.wijzigAlsBurger(dossier, BSN_PARTNER_1, new ChangeBabsVoorkeurenDto(true, List.of()));
            hervat.countDown();
            callback.get(10, TimeUnit.SECONDS);
            assertThat(intake.findStatus(dossier)).isEqualTo(DossierStatus.INGEDIEND);
            assertThat(betalen.findLaatsteBetaling(dossier).orElseThrow().status()).isEqualTo(BetalingStatus.GELUKT);
            long mail = administratie.findMails(dossier).getFirst().id();
            assertThat(administratie.findMail(dossier, mail).inhoud()).contains("Eigen trouwambtenaar");
        } finally {
            hervat.countDown();
        }
    }

    @Test
    void gelukteBetalingBlijftBewaardAlsIndienenNietMeerKan() {
        klok.zetOp(LocalDate.of(2026, 10, 26));
        maakBetaaldDossier();
        betalen.startBetaling(dossier, BSN_PARTNER_1, "https://example.org/retour");
        String kenmerk = provider.laatsteOpdracht().betalingskenmerk();
        intake.slaGetuigenOp(dossier, List.of(new SaveGetuigenDto(1, "Getuige Een")));
        TestTransaction.flagForCommit();
        TestTransaction.end();
        verwerker.verwerkUitslag(new BetaalUitslagMelding(kenmerk, null, null, BetaalUitslag.GELUKT));
        assertThat(betalen.findLaatsteBetaling(dossier).orElseThrow().status()).isEqualTo(BetalingStatus.GELUKT);
        assertThat(intake.findStatus(dossier)).isEqualTo(DossierStatus.CONCEPT);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void betaalbeslissingWachtOpToevoegenVanBetaaldeExtra(boolean beheer) throws Exception {
        klok.zetOp(LocalDate.of(2026, 10, 26));
        maakDossier(false);
        assertThat(intake.findByDossierId(dossier).totalPrijs().isPositive()).isFalse();
        TestTransaction.flagForCommit();
        TestTransaction.end();
        CountDownLatch extraGewijzigd = new CountDownLatch(1);
        CountDownLatch laatLos = new CountDownLatch(1);
        CountDownLatch betalenGestart = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Future<?> extra = pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(s -> {
                if (beheer) {
                    administratie.updateExtras(dossier, new ChangeExtrasDto(false, false, null, true));
                } else {
                    intake.slaExtrasOp(dossier, new SaveExtrasDto(false, false, null, true));
                }
                extraGewijzigd.countDown();
                await(laatLos);
            }));
            assertThat(extraGewijzigd.await(10, TimeUnit.SECONDS)).isTrue();
            Future<BetalingStartResultaat> betaling = pool.submit(() -> new TransactionTemplate(transactions).execute(s -> {
                betalenGestart.countDown();
                return betalen.startBetaling(dossier, BSN_PARTNER_1, "https://example.org/retour");
            }));
            assertThat(betalenGestart.await(10, TimeUnit.SECONDS)).isTrue();
            assertThatThrownBy(() -> betaling.get(300, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            laatLos.countDown();
            extra.get(10, TimeUnit.SECONDS);
            assertThat(betaling.get(10, TimeUnit.SECONDS)).isInstanceOf(BetalingStartResultaat.NaarBetaalprovider.class);
            assertThat(intake.findStatus(dossier)).isEqualTo(DossierStatus.CONCEPT);
            assertThat(provider.laatsteOpdracht().bedrag().isPositive()).isTrue();
        } finally {
            laatLos.countDown();
        }
    }

    @Test
    void burgerKanGeenBetaaldeExtraToevoegenNaGratisIndiening() throws Exception {
        klok.zetOp(LocalDate.of(2026, 10, 26));
        maakDossier(false);
        TestTransaction.flagForCommit();
        TestTransaction.end();
        CountDownLatch ingediend = new CountDownLatch(1);
        CountDownLatch laatLos = new CountDownLatch(1);
        CountDownLatch extraGestart = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Future<?> betaling = pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(s -> {
                assertThat(betalen.startBetaling(dossier, BSN_PARTNER_1, "https://example.org/retour"))
                        .isInstanceOf(BetalingStartResultaat.IngediendZonderBetaling.class);
                ingediend.countDown();
                await(laatLos);
            }));
            assertThat(ingediend.await(10, TimeUnit.SECONDS)).isTrue();
            Future<?> extra = pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(s -> {
                extraGestart.countDown();
                intake.slaExtrasOp(dossier, new SaveExtrasDto(false, false, null, true));
            }));
            assertThat(extraGestart.await(10, TimeUnit.SECONDS)).isTrue();
            assertThatThrownBy(() -> extra.get(300, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            laatLos.countDown();
            betaling.get(10, TimeUnit.SECONDS);
            assertThatThrownBy(() -> extra.get(10, TimeUnit.SECONDS)).hasCauseInstanceOf(DossierNietWijzigbaarException.class);
            assertThat(intake.findStatus(dossier)).isEqualTo(DossierStatus.INGEDIEND);
            assertThat(intake.findExtrasSelecties(dossier).internationaleAkte()).isFalse();
        } finally {
            laatLos.countDown();
        }
    }

    @Test
    void betaalbeslissingGebruiktActuelePrijsOokAlsHuwelijkstypeAlWasGeladen() throws Exception {
        klok.zetOp(LocalDate.of(2026, 10, 26));
        maakDossier(false);
        long typeId = huwelijkstypen.findAll().stream().filter(t -> t.soort() == CeremonieSoort.KLEIN)
                .findFirst().orElseThrow().id();
        oorspronkelijkType = huwelijkstypen.findById(typeId).orElseThrow();
        TestTransaction.flagForCommit();
        TestTransaction.end();
        CountDownLatch geladen = new CountDownLatch(1);
        CountDownLatch hervat = new CountDownLatch(1);
        try (var pool = Executors.newSingleThreadExecutor()) {
            Future<BetalingStartResultaat> betaling = pool.submit(() -> new TransactionTemplate(transactions).execute(s -> {
                assertThat(intake.findByDossierId(dossier).totalPrijs().isPositive()).isFalse();
                geladen.countDown();
                await(hervat);
                return betalen.startBetaling(dossier, BSN_PARTNER_1, "https://example.org/retour");
            }));
            assertThat(geladen.await(10, TimeUnit.SECONDS)).isTrue();
            var oud = oorspronkelijkType;
            huwelijkstypen.update(new ChangeMarriageTypeDto(oud.id(), oud.soort(), oud.titel(), oud.tekst(),
                    Bedrag.of("100.00"), oud.url(), oud.locatieId(), oud.active()));
            hervat.countDown();
            assertThat(betaling.get(10, TimeUnit.SECONDS)).isInstanceOf(BetalingStartResultaat.NaarBetaalprovider.class);
            assertThat(provider.laatsteOpdracht().bedrag()).isEqualTo(Bedrag.of("100.00"));
            assertThat(intake.findStatus(dossier)).isEqualTo(DossierStatus.CONCEPT);
        } finally {
            hervat.countDown();
        }
    }

    @Test
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    void gratisIndieningGebruiktActueleBoekjesprijsOokInSamenvattingEnMail() throws Exception {
        klok.zetOp(LocalDate.of(2026, 10, 26));
        maakDossier(false);
        boekjeId = trouwboekjes.create(new CreateTrouwboekjeDto("Testboekje", "Beschrijving", null,
                Bedrag.of("50.00"), null, null));
        intake.slaExtrasOp(dossier, new SaveExtrasDto(false, false, boekjeId, false));
        long versie = intake.findPartnerGegevens(dossier).getFirst().versie();
        intake.slaContactGegevensOp(dossier, 1, versie, null, new Emailadres("partner@example.com"));
        TestTransaction.flagForCommit();
        TestTransaction.end();
        CountDownLatch geladen = new CountDownLatch(1);
        CountDownLatch hervat = new CountDownLatch(1);
        try (var pool = Executors.newSingleThreadExecutor()) {
            Future<?> betaling = pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(s -> {
                assertThat(intake.findByDossierId(dossier).totalPrijs()).isEqualTo(Bedrag.of("50.00"));
                geladen.countDown();
                await(hervat);
                assertThat(betalen.startBetaling(dossier, BSN_PARTNER_1, "https://example.org/retour"))
                        .isInstanceOf(BetalingStartResultaat.IngediendZonderBetaling.class);
                assertThat(intake.findByDossierId(dossier).totalPrijs()).isEqualTo(Bedrag.ZERO);
            }));
            assertThat(geladen.await(10, TimeUnit.SECONDS)).isTrue();
            trouwboekjes.update(new ChangeTrouwboekjeDto(boekjeId, "Testboekje", "Beschrijving", null,
                    Bedrag.ZERO, null, null));
            hervat.countDown();
            betaling.get(10, TimeUnit.SECONDS);
            long mail = administratie.findMails(dossier).getFirst().id();
            String inhoud = administratie.findMail(dossier, mail).inhoud();
            assertThat(inhoud).contains("Totaal: 0").doesNotContain("Testboekje (50)");
            assertThat(intake.findStatus(dossier)).isEqualTo(DossierStatus.INGEDIEND);
        } finally {
            hervat.countDown();
        }
    }

    private void maakBetaaldDossier() {
        maakDossier(true);
    }

    private void maakDossier(boolean betaald) {
        locatieId = intake.findAllMarriageTypes().stream().filter(t -> t.soort() == CeremonieSoort.KLEIN)
                .findFirst().orElseThrow().locatieId();
        List<Long> bestaande = locaties.findBeschikbaarheden(locatieId).stream().map(ListBeschikbaarheidDto::id).toList();
        dossier = betaald ? testData.maakCompleetBetaaldDossier() : testData.maakCompleetDossier();
        toegevoegdeBeschikbaarheden = locaties.findBeschikbaarheden(locatieId).stream()
                .map(ListBeschikbaarheidDto::id).filter(id -> !bestaande.contains(id)).toList();
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
