package nl.rotterdam.verbonden.core.features.dossier_audit.ui;

import nl.rotterdam.verbonden.core.features.dossier_audit.application.DossierAuditService;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "auditor", roles = Roles.AUDIT)
class HashKetenPageTest extends BaseWicketTest {

    @Autowired
    private DossierAuditService dossierAuditService;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void controleren_toontDeUitkomstEnDeLaatsteHash() {
        dossierAuditService.registreer(UUID.randomUUID(), AuditActie.DOSSIER_BEKEKEN);
        String laatsteHash = jdbc.queryForObject("SELECT hash FROM dossier_audit_log ORDER BY id DESC LIMIT 1",
                String.class);
        tester.startPage(HashKetenPage.class);
        tester.assertInvisible(pad("uitkomst"));

        // Zoals een browser: anders weigert Wicket\'s CSRF-bescherming de POST

        tester.getRequest().setHeader("Origin", "http://localhost");

        formTester("controleForm").submit(veld("controleForm", "controleerButton"));

        tester.assertVisible(pad("uitkomst"));
        tester.assertInvisible(pad("nietNoteren"));
        assertThat(tester.getLastResponseAsString()).contains("De keten klopt.", laatsteHash);
        assertPaginaSerialiseerbaar();
    }

    @Test
    void onbekendeEerdereHash_wordtGemeld() {
        dossierAuditService.registreer(UUID.randomUUID(), AuditActie.DOSSIER_BEKEKEN);
        tester.startPage(HashKetenPage.class);

        // Zoals een browser: anders weigert Wicket\'s CSRF-bescherming de POST

        tester.getRequest().setHeader("Origin", "http://localhost");

        var form = formTester("controleForm");
        form.setValue(veld("controleForm", "eerdereHash"), "0".repeat(64));
        form.submit(veld("controleForm", "controleerButton"));

        assertThat(tester.getLastResponseAsString()).contains("de hash van de vorige controle staat er niet in");
    }

    @Test
    void gewijzigdeKeten_toontGeenHashOmTeNoteren() {
        dossierAuditService.registreer(UUID.randomUUID(), AuditActie.DOSSIER_BEKEKEN);
        dossierAuditService.registreer(UUID.randomUUID(), AuditActie.DOSSIER_BEKEKEN);
        // Zoals iemand met toegang tot de database: een regel buiten de applicatie om wijzigen
        jdbc.update("UPDATE dossier_audit_log SET medewerker = 'iemand_anders' "
                + "WHERE id = (SELECT max(id) - 1 FROM dossier_audit_log)");
        tester.startPage(HashKetenPage.class);

        // Zoals een browser: anders weigert Wicket's CSRF-bescherming de POST
        tester.getRequest().setHeader("Origin", "http://localhost");
        formTester("controleForm").submit(veld("controleForm", "controleerButton"));

        assertThat(tester.getLastResponseAsString()).contains("De keten klopt niet vanaf regel",
                "Noteer nu geen nieuwe hash");
        tester.assertInvisible(pad("hashOmTeNoteren"));
    }
}
