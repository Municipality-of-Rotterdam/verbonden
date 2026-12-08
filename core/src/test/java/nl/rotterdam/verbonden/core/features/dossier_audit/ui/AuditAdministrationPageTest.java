package nl.rotterdam.verbonden.core.features.dossier_audit.ui;

import nl.rotterdam.verbonden.core.features.dossier_audit.application.DossierAuditService;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;
import org.apache.wicket.util.tester.FormTester;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "auditor", roles = Roles.AUDIT)
class AuditAdministrationPageTest extends BaseWicketTest {

    @Autowired
    private DossierAuditService dossierAuditService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private CompleetDossierTestData testData;

    @Test
    void openen_isNogGeenZoekopdracht() {
        tester.startPage(AuditAdministrationPage.class);

        tester.assertRenderedPage(AuditAdministrationPage.class);
        tester.assertInvisible(pad("resultaat"));
        assertThat(aantalKeerGezocht()).isZero();
        assertPaginaSerialiseerbaar();
    }

    @Test
    void zoeken_toontDeRegelsVanHetDossier() {
        UUID dossierId = UUID.randomUUID();
        dossierAuditService.registreer(dossierId, AuditActie.DOSSIER_BEKEKEN);
        tester.startPage(AuditAdministrationPage.class);

        // Zoals een browser: anders weigert Wicket\'s CSRF-bescherming de POST

        tester.getRequest().setHeader("Origin", "http://localhost");

        FormTester form = formTester("zoekForm");
        form.setValue(veld("zoekForm", "dossier"), dossierId.toString());
        form.submit(veld("zoekForm", "zoekButton"));

        tester.assertVisible(pad("resultaat"));
        assertThat(tester.getLastResponseAsString()).contains("1 regel gevonden.", "Dossier bekeken",
                dossierId.toString());
        assertThat(aantalKeerGezocht()).isEqualTo(1);
        assertPaginaSerialiseerbaar();
    }

    @Test
    void dossierOpzoeken_enAuditregelsTonen() {
        UUID dossierId = testData.maakConceptDossier();
        dossierAuditService.registreer(dossierId, AuditActie.DOSSIER_BEKEKEN);
        tester.startPage(AuditAdministrationPage.class);

        tester.getRequest().setHeader("Origin", "http://localhost");
        FormTester form = formTester("dossierZoekForm");
        form.setValue(veld("dossierZoekForm", "zoekterm"), dossierId.toString());
        form.submit(veld("dossierZoekForm", "dossierZoekButton"));

        assertThat(tester.getLastResponseAsString()).contains(dossierId.toString(), "Auditregels tonen");
        tester.assertInvisible(pad("resultaat"));

        tester.getRequest().setHeader("Origin", "http://localhost");
        formTester("dossierZoekForm").submit(veld("dossierZoekForm", "toonRegels"));

        tester.assertVisible(pad("resultaat"));
        assertThat(tester.getLastResponseAsString()).contains("1 regel gevonden.", "Dossier bekeken");
        assertPaginaSerialiseerbaar();
    }

    @Test
    void ongeldigDossierId_geeftEenFoutmeldingEnZoektNiet() {
        tester.startPage(AuditAdministrationPage.class);

        // Zoals een browser: anders weigert Wicket\'s CSRF-bescherming de POST

        tester.getRequest().setHeader("Origin", "http://localhost");

        FormTester form = formTester("zoekForm");
        form.setValue(veld("zoekForm", "dossier"), "geen-uuid");
        form.submit(veld("zoekForm", "zoekButton"));

        assertThat(tester.getLastResponseAsString()).contains("Dit is geen geldig dossier-ID.");
        assertThat(aantalKeerGezocht()).isZero();
    }

    @Test
    void exporteren_geeftEenCsvBestand() {
        UUID dossierId = UUID.randomUUID();
        dossierAuditService.registreer(dossierId, AuditActie.DOSSIER_BEKEKEN);
        tester.startPage(AuditAdministrationPage.class);

        // Zoals een browser: anders weigert Wicket\'s CSRF-bescherming de POST

        tester.getRequest().setHeader("Origin", "http://localhost");

        FormTester form = formTester("zoekForm");
        form.setValue(veld("zoekForm", "dossier"), dossierId.toString());
        form.submit(veld("zoekForm", "exporteerButton"));

        assertThat(tester.getLastResponse().getHeader("Content-Disposition")).contains("auditlog.csv");
        assertThat(tester.getLastResponse().getDocument()).contains("DOSSIER_BEKEKEN;" + dossierId);
    }

    private int aantalKeerGezocht() {
        return jdbc.queryForObject("SELECT count(*) FROM dossier_audit_log WHERE actie = 'AUDITLOG_DOORZOCHT' "
                + "AND medewerker = 'auditor'", Integer.class);
    }
}
