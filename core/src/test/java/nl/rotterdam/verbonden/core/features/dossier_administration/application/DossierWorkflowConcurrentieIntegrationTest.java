package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreatePartnerDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ToewijzingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.ChangeIntakeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;

@VerbondenIntegrationTest
@WithMockUser(username = "beheerder", roles = Roles.BEHEER)
class DossierWorkflowConcurrentieIntegrationTest {
    @Autowired private DossierWorkflowService workflow;
    @Autowired private MarriageIntakeService intake;
    @Autowired private DossierAdministrationService dossiers;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private CompleetDossierTestData testData;
    @Autowired private LocationAdministrationService locaties;
    private final List<UUID> aangemaakt = new ArrayList<>();
    private final List<Long> beschikbaarheden = new ArrayList<>();

    @AfterEach
    void opruimen() {
        aangemaakt.forEach(intake::delete);
        beschikbaarheden.forEach(locaties::deleteBeschikbaarheid);
    }

    @Test
    void batchWordtVolledigTeruggedraaidBijOngeldigDossier() {
        UUID a = maakIngediendDossier();
        UUID b = testData.maakCompleetDossier(new BurgerServiceNummer("999990007"),
                new BurgerServiceNummer("999990019"));
        aangemaakt.add(b);
        intake.dienIn(b);
        List<UUID> ids = List.of(a, b).stream().sorted().toList();
        workflow.wijzigStatus(ids.get(1), DossierStatus.GEANNULEERD);
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(ids.get(0), "100", null),
                new ToewijzingDto(ids.get(1), "100", null)))).isInstanceOf(IllegalStateException.class);
        assertThat(workflow.findWorkflow(ids.get(0)).status()).isEqualTo(DossierStatus.INGEDIEND);
        assertThat(workflow.findWorkflow(ids.get(0)).historie()).hasSize(2);
    }

    @Test
    void gelijktijdigeBevestigingenKunnenElkaarNietOverschrijven() throws Exception {
        UUID id = maakIngediendDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "100", null)));
        workflow.wijzigStatus(id, DossierStatus.IN_BEHANDELING);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var eerste = executor.submit(() -> wijsToeNaStart(id, "200", start));
            var tweede = executor.submit(() -> wijsToeNaStart(id, "300", start));
            start.countDown();
            assertThat(List.of(eerste.get(30, TimeUnit.SECONDS), tweede.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }
        assertThat(workflow.findWorkflow(id).behandelaar()).isIn("200", "300");
        assertThat(workflow.findWorkflow(id).historie()).hasSize(5);
    }

    @Test
    void verouderdeBurgerWijzigingSchrijftWorkflowstatusNietOpnieuw() throws Exception {
        UUID id = maakDossier("999990007");
        CountDownLatch geladen = new CountDownLatch(1);
        CountDownLatch doorgaan = new CountDownLatch(1);
        try (var executor = Executors.newSingleThreadExecutor()) {
            var wijziging = executor.submit(() -> {
                new TransactionTemplate(transactions).executeWithoutResult(status -> {
                    intake.updateIntake(id, new ChangeIntakeDto(
                            RegistratieType.GEREGISTREERD_PARTNERSCHAP, huwelijkstypeId(intake, CeremonieSoort.KLEIN), null));
                    geladen.countDown();
                    try {
                        if (!doorgaan.await(30, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Timeout");
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(e);
                    }
                });
                return true;
            });
            try {
                assertThat(geladen.await(30, TimeUnit.SECONDS)).isTrue();
                workflow.wijzigStatus(id, DossierStatus.GEANNULEERD);
            } finally {
                doorgaan.countDown();
            }
            assertThat(wijziging.get(30, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(workflow.findWorkflow(id).status()).isEqualTo(DossierStatus.GEANNULEERD);
        assertThat(workflow.findWorkflow(id).behandelaar()).isNull();
        assertThat(intake.findByDossierId(id).registratieType())
                .isEqualTo(RegistratieType.GEREGISTREERD_PARTNERSCHAP);
    }

    @Test
    void verouderdeIndieningKanAnnuleringNietOngedaanMaken() throws Exception {
        long locatieId = intake.findAllMarriageTypes().stream().filter(t -> t.soort() == CeremonieSoort.KLEIN)
                .findFirst().orElseThrow().locatieId();
        var eerder = locaties.findBeschikbaarheden(locatieId).stream().map(b -> b.id()).toList();
        UUID id;
        try {
            id = testData.maakCompleetDossier();
            aangemaakt.add(id);
        } finally {
            locaties.findBeschikbaarheden(locatieId).stream().map(b -> b.id())
                    .filter(b -> !eerder.contains(b)).forEach(beschikbaarheden::add);
        }
        CountDownLatch geladen = new CountDownLatch(1);
        CountDownLatch doorgaan = new CountDownLatch(1);
        try (var executor = Executors.newSingleThreadExecutor()) {
            var indiening = executor.submit(() -> {
                try {
                    new TransactionTemplate(transactions).executeWithoutResult(status -> {
                        assertThat(intake.findStatus(id)).isEqualTo(DossierStatus.CONCEPT);
                        geladen.countDown();
                        try {
                            if (!doorgaan.await(30, TimeUnit.SECONDS)) {
                                throw new IllegalStateException("Timeout");
                            }
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(e);
                        }
                        intake.dienIn(id);
                    });
                    return false;
                } catch (nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietWijzigbaarException e) {
                    return true;
                }
            });
            try {
                assertThat(geladen.await(30, TimeUnit.SECONDS)).isTrue();
                workflow.wijzigStatus(id, DossierStatus.GEANNULEERD);
            } finally {
                doorgaan.countDown();
            }
            assertThat(indiening.get(30, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(intake.findStatus(id)).isEqualTo(DossierStatus.GEANNULEERD);
        assertThat(workflow.findWorkflow(id).status()).isEqualTo(DossierStatus.GEANNULEERD);
    }

    /** De partner opent de uitnodiging, maar een medewerker voegt partner 2 toe voordat de partner accepteert. */
    @Test
    void uitnodigingAccepterenNaToevoegenDoorMedewerker_geeftGeenDerdePartner() throws Exception {
        UUID id = maakDossier("999990007");
        CountDownLatch geladen = new CountDownLatch(1);
        CountDownLatch doorgaan = new CountDownLatch(1);
        try (var executor = Executors.newSingleThreadExecutor()) {
            var accepteren = executor.submit(() -> {
                try {
                    new TransactionTemplate(transactions).executeWithoutResult(status -> {
                        // Laadt het dossier met één partner in deze transactie
                        intake.findPartnerGegevens(id);
                        geladen.countDown();
                        try {
                            if (!doorgaan.await(30, TimeUnit.SECONDS)) {
                                throw new AssertionError("Timeout");
                            }
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new AssertionError(e);
                        }
                        intake.acceptInvitation(id, new BurgerServiceNummer("999990032"));
                    });
                    return false;
                } catch (IllegalStateException e) {
                    return true;
                }
            });
            try {
                assertThat(geladen.await(30, TimeUnit.SECONDS)).isTrue();
                dossiers.createPartner(id, new CreatePartnerDto(new BurgerServiceNummer("999990019"),
                        null, null, null, null, true));
            } finally {
                doorgaan.countDown();
            }
            assertThat(accepteren.get(30, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(intake.findPartnerGegevens(id)).extracting(partner -> partner.bsn().getValue())
                .containsExactly("999990007", "999990019");
    }

    private boolean wijsToeNaStart(UUID id, String behandelaar, CountDownLatch start) throws InterruptedException {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("verdeler", "nvt",
                List.of(new SimpleGrantedAuthority("ROLE_WERKVERDELER"))));
        try {
            start.await();
            workflow.wijsToe(List.of(new ToewijzingDto(id, behandelaar, "100")));
            return true;
        } catch (IllegalStateException e) {
            return false;
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private UUID maakIngediendDossier() {
        long locatieId = intake.findAllMarriageTypes().stream().filter(t -> t.soort() == CeremonieSoort.KLEIN)
                .findFirst().orElseThrow().locatieId();
        var eerder = locaties.findBeschikbaarheden(locatieId).stream().map(b -> b.id()).toList();
        try {
            UUID id = testData.maakCompleetDossier();
            aangemaakt.add(id);
            intake.dienIn(id);
            return id;
        } finally {
            locaties.findBeschikbaarheden(locatieId).stream().map(b -> b.id())
                    .filter(b -> !eerder.contains(b)).forEach(beschikbaarheden::add);
        }
    }

    private UUID maakDossier(String bsn) {
        UUID id = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(intake, CeremonieSoort.KLEIN), null,
                new BurgerServiceNummer(bsn)));
        aangemaakt.add(id);
        return id;
    }
}
