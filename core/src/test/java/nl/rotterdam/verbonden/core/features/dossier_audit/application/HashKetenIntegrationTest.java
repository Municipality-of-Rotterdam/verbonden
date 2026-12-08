package nl.rotterdam.verbonden.core.features.dossier_audit.application;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditDetails;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditWijzigingen;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.HashKetenControle;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * De hash-keten van het auditlog: klopt na het vastleggen via de applicatie, en breekt wanneer een regel buiten de
 * applicatie om wordt gewijzigd of verwijderd.
 */
@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = {Roles.BEHEER, Roles.AUDIT})
class HashKetenIntegrationTest {

    @Autowired
    private DossierAuditService dossierAuditService;

    @Autowired
    private AuditRaadplegingService auditRaadplegingService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TransactionTemplate transactie;

    @Test
    void ketenKlopt_naVastleggenMetEnZonderDetails() {
        List<Long> ids = legDrieRegelsVast();

        HashKetenControle controle = auditRaadplegingService.controleerHashKeten(null);

        assertThat(controle.klopt()).isTrue();
        assertThat(controle.gecontroleerd()).isGreaterThanOrEqualTo(3);
        assertThat(controle.laatsteHash()).isEqualTo(hash(ids.getLast()));
    }

    @Test
    void elkeRegelBevatDeHashVanDeVorige() {
        List<Long> ids = legDrieRegelsVast();

        assertThat(ids.stream().map(this::hash).distinct()).hasSize(3).allMatch(h -> h.matches("[0-9a-f]{64}"));
    }

    @Test
    void eerderGenoteerdeHash_inDeKeten() {
        List<Long> ids = legDrieRegelsVast();
        String genoteerd = auditRaadplegingService.controleerHashKeten(null).laatsteHash();
        legDrieRegelsVast();

        HashKetenControle controle = auditRaadplegingService.controleerHashKeten(" " + genoteerd.toUpperCase() + " ");

        assertThat(genoteerd).isEqualTo(hash(ids.getLast()));
        assertThat(controle.eerdereHashGevonden()).isTrue();
        assertThat(controle.klopt()).isTrue();
    }

    @Test
    void onbekendeEerdereHash_kloptNiet() {
        legDrieRegelsVast();

        HashKetenControle controle = auditRaadplegingService.controleerHashKeten("0".repeat(64));

        assertThat(controle.eersteAfwijkingId()).isNull();
        assertThat(controle.eerdereHashGevonden()).isFalse();
        assertThat(controle.klopt()).isFalse();
    }

    @Test
    void controleren_legtDeControleVast() {
        legDrieRegelsVast();

        HashKetenControle controle = auditRaadplegingService.controleerHashKeten(null);

        String details = jdbc.queryForObject("SELECT details FROM dossier_audit_log WHERE actie = "
                + "'HASHKETEN_GECONTROLEERD' AND dossier_uuid IS NULL ORDER BY id DESC LIMIT 1", String.class);
        assertThat(details).contains(controle.laatsteHash(), "\"klopt\": true");
    }

    @Test
    void gewijzigdeRegel_breektDeKeten() {
        List<Long> ids = legDrieRegelsVast();
        jdbc.update("UPDATE dossier_audit_log SET medewerker = 'iemand anders' WHERE id = ?", ids.get(1));

        HashKetenControle controle = auditRaadplegingService.controleerHashKeten(null);

        assertThat(controle.klopt()).isFalse();
        assertThat(controle.eersteAfwijkingId()).isEqualTo(ids.get(1));
    }

    @Test
    void gewijzigdeDetails_brekenDeKeten() {
        List<Long> ids = legDrieRegelsVast();
        jdbc.update("""
                UPDATE dossier_audit_log SET details = '{"wijzigingen": [{"veld": "status"}]}' WHERE id = ?""",
                ids.get(2));

        assertThat(auditRaadplegingService.controleerHashKeten(null).eersteAfwijkingId()).isEqualTo(ids.get(2));
    }

    @Test
    void verwijderdeRegel_breektDeKetenBijDeVolgende() {
        List<Long> ids = legDrieRegelsVast();
        jdbc.update("DELETE FROM dossier_audit_log WHERE id = ?", ids.get(1));

        assertThat(auditRaadplegingService.controleerHashKeten(null).eersteAfwijkingId()).isEqualTo(ids.get(2));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void gelijktijdigeTransacties_blijvenEenKeten() throws Exception {
        Authentication medewerker = SecurityContextHolder.getContext().getAuthentication();
        int aantal = 8;
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService threads = Executors.newFixedThreadPool(aantal)) {
            List<Future<?>> taken = new ArrayList<>();
            for (int i = 0; i < aantal; i++) {
                taken.add(threads.submit(() -> {
                    SecurityContextHolder.getContext().setAuthentication(medewerker);
                    start.await();
                    for (int j = 0; j < 5; j++) {
                        transactie.executeWithoutResult(status ->
                                dossierAuditService.registreer(UUID.randomUUID(), AuditActie.DOSSIER_BEKEKEN));
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> taak : taken) {
                taak.get();
            }
        }

        assertThat(auditRaadplegingService.controleerHashKeten(null).klopt()).isTrue();
    }

    private List<Long> legDrieRegelsVast() {
        UUID dossierId = UUID.randomUUID();
        dossierAuditService.registreer(dossierId, AuditActie.DOSSIER_BEKEKEN);
        dossierAuditService.registreer(dossierId, AuditActie.DOSSIER_GEANNULEERD, new AuditWijzigingen()
                .metWaarden("status", "INGEDIEND", "GEANNULEERD")
                .details());
        dossierAuditService.registreer(dossierId, AuditActie.NOTITIE_TOEGEVOEGD, AuditDetails.vanId(42));
        return jdbc.queryForList("SELECT id FROM dossier_audit_log WHERE dossier_uuid = ? ORDER BY id", Long.class,
                dossierId);
    }

    private String hash(long id) {
        return jdbc.queryForObject("SELECT hash FROM dossier_audit_log WHERE id = ?", String.class, id);
    }
}
