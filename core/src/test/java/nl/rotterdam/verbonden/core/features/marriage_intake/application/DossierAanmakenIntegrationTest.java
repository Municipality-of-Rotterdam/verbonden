package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Een burger die snel een paar keer op een ceremonieknop klikt, stuurt meerdere requests die elk een dossier willen
 * aanmaken. Er mag er maar één ontstaan (issue #177).
 * <p>
 * Bewust zonder {@code @Transactional}: de requests draaien elk in hun eigen transactie, en pas na een commit kan de
 * ene het dossier van de andere zien. De testdata wordt daarom opgeruimd in {@link #opruimen()}.
 */
@VerbondenIntegrationTest
class DossierAanmakenIntegrationTest {

    private static final BurgerServiceNummer BSN = new BurgerServiceNummer("999990068");

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    private final Set<UUID> aangemaakteDossiers = new HashSet<>();

    @AfterEach
    void opruimen() {
        aangemaakteDossiers.forEach(marriageIntakeService::delete);
    }

    @Test
    void nogmaalsKiezen_wijzigtHetBestaandeDossier() {
        long klein = huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN);
        long groot = huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT);

        UUID eerste = maakDossier(klein);
        UUID tweede = maakDossier(groot);

        assertThat(tweede).isEqualTo(eerste);
        assertThat(marriageIntakeService.findDossierIdByBsn(BSN)).contains(eerste);
        assertThat(marriageIntakeService.findByDossierId(eerste).ceremonieSoort()).isEqualTo(CeremonieSoort.GROOT);
    }

    @Test
    void gelijktijdigKiezen_maaktEenDossier() throws Exception {
        long groot = huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT);
        int aantalKlikken = 3;
        CountDownLatch start = new CountDownLatch(1);
        Callable<UUID> klik = () -> {
            start.await();
            return marriageIntakeService.create(new CreateDossierDto(RegistratieType.HUWELIJK, groot, null, BSN));
        };

        List<Future<UUID>> klikken;
        try (ExecutorService executor = Executors.newFixedThreadPool(aantalKlikken)) {
            klikken = Stream.generate(() -> executor.submit(klik)).limit(aantalKlikken).toList();
            start.countDown();
        }
        for (Future<UUID> resultaat : klikken) {
            aangemaakteDossiers.add(resultaat.get());
        }

        assertThat(aangemaakteDossiers).hasSize(1);
        assertThat(marriageIntakeService.findDossierIdByBsn(BSN)).contains(aangemaakteDossiers.iterator().next());
    }

    private UUID maakDossier(long huwelijkstypeId) {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId, null, BSN));
        aangemaakteDossiers.add(dossierId);
        return dossierId;
    }
}
