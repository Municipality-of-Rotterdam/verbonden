package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class DossiernummerIntegrationTest {

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private DossiernummerService dossiernummerService;

    @Autowired
    private InstelbareKlok klok;

    @AfterEach
    void zetKlokTerug() {
        klok.zetTerug();
    }

    @Test
    void nieuwDossier_krijgtNummerMetJaarMaandEnVolgnummer() {
        klok.zetOp(LocalDate.of(2031, 3, 5));
        dossiernummerService.volgendDossiernummer(LocalDate.of(2031, 3, 1));

        assertThat(dossiernummer(testData.maakConceptDossier())).isEqualTo("vb-2031-mrt-2");
    }

    @Test
    void volgnummer_begintElkeMaandOpnieuw() {
        assertThat(dossiernummerService.volgendDossiernummer(LocalDate.of(2032, 1, 31))).isEqualTo("vb-2032-jan-1");
        assertThat(dossiernummerService.volgendDossiernummer(LocalDate.of(2032, 1, 1))).isEqualTo("vb-2032-jan-2");
        assertThat(dossiernummerService.volgendDossiernummer(LocalDate.of(2032, 2, 1))).isEqualTo("vb-2032-feb-1");
    }

    @Test
    void maanden_hebbenNederlandseAfkortingenVanDrieLetters() {
        List<String> maanden = java.util.stream.IntStream.rangeClosed(1, 12)
                .mapToObj(maand -> dossiernummerService.volgendDossiernummer(LocalDate.of(2033, maand, 1)))
                .toList();

        assertThat(maanden).containsExactly("vb-2033-jan-1", "vb-2033-feb-1", "vb-2033-mrt-1", "vb-2033-apr-1",
                "vb-2033-mei-1", "vb-2033-jun-1", "vb-2033-jul-1", "vb-2033-aug-1", "vb-2033-sep-1",
                "vb-2033-okt-1", "vb-2033-nov-1", "vb-2033-dec-1");
    }

    private String dossiernummer(UUID dossierId) {
        return dossierAdministrationService.findDetail(dossierId).dossiernummer();
    }
}
