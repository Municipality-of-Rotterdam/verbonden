package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.AfspraakInVerledenException;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Een medewerker plant een ceremonie niet op een datum vóór vandaag. Vandaag mag wel, ook een tijd die al voorbij is.
 * De klok staat op het midden van de dag, dus 09:20 is vandaag al voorbij.
 */
@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
@ParameterizedClass(name = "vandaag = {0}")
@MethodSource("testdatums")
class AfspraakInVerledenIntegrationTest {

    private static final LocalTime VOORBIJ = LocalTime.of(9, 20);

    static Stream<LocalDate> testdatums() {
        LocalDate maandagVoorMaandovergang = LocalDate.of(2026, 10, 26);
        return Stream.concat(
                Stream.iterate(maandagVoorMaandovergang, d -> d.plusDays(1)).limit(7),
                Stream.of(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1)));
    }

    @Parameter
    private LocalDate vandaag;

    @Autowired
    private InstelbareKlok klok;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private CompleetDossierTestData testData;

    private UUID dossierId;

    @BeforeEach
    void maakDossier() {
        klok.zetOp(vandaag);
        testData.maakBeschikbaarheidVoorKleinHuwelijk();
        dossierId = testData.maakConceptDossier();
    }

    @AfterEach
    void zetKlokTerug() {
        klok.zetTerug();
    }

    @Test
    void gisteren_wordtGeweigerdMetMelding() {
        LocalDate gisteren = vandaag.minusDays(1);

        assertThatThrownBy(() -> dossierAdministrationService.updateAfspraak(dossierId, gisteren, VOORBIJ))
                .isInstanceOf(AfspraakInVerledenException.class)
                .hasMessageContaining("vóór vandaag")
                .hasMessageContaining("Kies vandaag of een latere datum");
        assertThat(dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk()).isNull();
    }

    @Test
    void gisteren_heeftGeenVrijeTijden() {
        assertThat(dossierAdministrationService.findBeschikbareTijden(dossierId, vandaag.minusDays(1))).isEmpty();
    }

    @Test
    void vandaag_ookEenTijdDieVoorbijIs_wordtGeaccepteerd() {
        assertThat(dossierAdministrationService.findBeschikbareTijden(dossierId, vandaag)).contains(VOORBIJ);

        dossierAdministrationService.updateAfspraak(dossierId, vandaag, VOORBIJ);

        assertThat(dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk())
                .isEqualTo(LocalDateTime.of(vandaag, VOORBIJ));
    }

    @Test
    void morgen_wordtGeaccepteerd() {
        LocalDate morgen = vandaag.plusDays(1);
        assertThat(dossierAdministrationService.findBeschikbareTijden(dossierId, morgen)).contains(VOORBIJ);

        dossierAdministrationService.updateAfspraak(dossierId, morgen, VOORBIJ);

        assertThat(dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk())
                .isEqualTo(LocalDateTime.of(morgen, VOORBIJ));
    }
}
