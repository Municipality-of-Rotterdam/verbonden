package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TijdslotNietBeschikbaarException;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Bewust zonder {@code @Transactional}: twee boekingen in twee transacties moeten op elkaar wachten. De testdata wordt
 * daarom opgeruimd in {@link #opruimen()}.
 */
@VerbondenIntegrationTest
class TijdslotGelijktijdigBoekenIntegrationTest {

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private InstelbareKlok klok;

    private final List<UUID> dossiers = new ArrayList<>();
    private long locatieId;
    private Set<Long> beschikbaarhedenVooraf;

    @BeforeEach
    void maakBeschikbaarheid() {
        klok.zetOp(LocalDate.of(2026, 12, 15));
        locatieId = marriageIntakeService.findAllMarriageTypes().stream()
                .filter(type -> type.soort() == CeremonieSoort.KLEIN)
                .map(IntakeMarriageTypeDto::locatieId)
                .findFirst()
                .orElseThrow();
        beschikbaarhedenVooraf = beschikbaarheden();
        testData.maakBeschikbaarheidVoorKleinHuwelijk();
    }

    @AfterEach
    void opruimen() {
        klok.zetTerug();
        dossiers.forEach(marriageIntakeService::delete);
        beschikbaarheden().stream()
                .filter(id -> !beschikbaarhedenVooraf.contains(id))
                .forEach(locationAdministrationService::deleteBeschikbaarheid);
    }

    @Test
    void tweeParenBoekenTegelijkHetzelfdeTijdslot_alleenHetEerstePaarKrijgtHet() throws Exception {
        UUID eerste = maakDossier("999990007");
        UUID tweede = maakDossier("999990019");
        LocalDateTime slot = marriageIntakeService.findAllBeschikbareSlots(eerste).iterator().next();

        try (var executor = Executors.newSingleThreadExecutor()) {
            Future<?> tweedeBoeking = new TransactionTemplate(transactionManager).execute(status -> {
                boek(eerste, slot);
                // De eerste boeking is nog niet vastgelegd: de tweede ziet hem niet en moet dus wachten
                Future<?> boeking = executor.submit(() -> boek(tweede, slot));
                wachtTotEenBoekingOpDeLockWacht(slot.toLocalDate());
                assertThat(boeking.isDone()).isFalse();
                return boeking;
            });

            assertThatThrownBy(() -> tweedeBoeking.get(30, TimeUnit.SECONDS))
                    .isInstanceOf(ExecutionException.class)
                    .hasCauseInstanceOf(TijdslotNietBeschikbaarException.class);
        }
        assertThat(marriageIntakeService.findDatumTijdHuwelijk(eerste)).isEqualTo(slot);
        assertThat(marriageIntakeService.findDatumTijdHuwelijk(tweede)).isNull();
    }

    /**
     * Kijkt in de database of er een transactie op de lock van deze dag wacht. Alleen een timeout op de tweede boeking
     * bewijst dat niet: die kan ook nog niet begonnen zijn.
     */
    private void wachtTotEenBoekingOpDeLockWacht(LocalDate dag) {
        Instant uiterlijk = Instant.now().plus(Duration.ofSeconds(10));
        while (aantalWachtendOpLock(dag) == 0) {
            assertThat(Instant.now()).as("de tweede boeking wacht op de lock van %s", dag).isBefore(uiterlijk);
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    /** Een advisory lock met twee sleutels staat in pg_locks met de tweede sleutel, hier de dag, in objid. */
    private int aantalWachtendOpLock(LocalDate dag) {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM pg_locks
                WHERE locktype = 'advisory'
                  AND NOT granted
                  AND database = (SELECT oid FROM pg_database WHERE datname = current_database())
                  AND objid = ?::int::oid
                """, Integer.class, (int) dag.toEpochDay());
    }

    private void boek(UUID dossierId, LocalDateTime slot) {
        marriageIntakeService.slaAfspraakOp(dossierId, slot.toLocalDate(), slot.toLocalTime());
    }

    private UUID maakDossier(String bsn) {
        UUID dossierId = testData.maakConceptDossier(new BurgerServiceNummer(bsn));
        dossiers.add(dossierId);
        return dossierId;
    }

    private Set<Long> beschikbaarheden() {
        return locationAdministrationService.findBeschikbaarheden(locatieId).stream()
                .map(ListBeschikbaarheidDto::id)
                .collect(Collectors.toSet());
    }
}
