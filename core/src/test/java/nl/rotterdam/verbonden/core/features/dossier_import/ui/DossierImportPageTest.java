package nl.rotterdam.verbonden.core.features.dossier_import.ui;

import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierAdministrationPage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierDetailPage;
import nl.rotterdam.verbonden.core.features.dossier_import.application.DossierImportService;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.DossierImportResultaat;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
class DossierImportPageTest extends BaseWicketTest {

    @Autowired
    private DossierImportService dossierImportService;

    @Test
    @WithMockUser(username = "beheerder", roles = Roles.BEHEER)
    void beheer_zietDeImportpaginaEnDeLinkInDeDossierlijst() {
        tester.startPage(DossierAdministrationPage.class);
        tester.assertContains("Import dossiers");
        tester.assertContains("Alle kanalen");

        tester.startPage(DossierImportPage.class);
        tester.assertRenderedPage(DossierImportPage.class);
        tester.assertContains("Download template");
        assertThat(tester.getLastResponseAsString()).contains("Controleren").doesNotContain(">Importeren<");
    }

    /** Buiten /beheer/** geldt de beveiliging van de burgerpagina's en krijgt een medewerker 403. */
    @Test
    @WithMockUser(username = "beheerder", roles = Roles.BEHEER)
    void pagina_staatOnderBeheer() {
        tester.startPage(DossierImportPage.class);

        assertThat(tester.getRequestCycle().urlFor(DossierImportPage.class, null).toString())
                .endsWith("beheer/dossiers/import");
    }

    @Test
    @WithMockUser(username = "medewerker", roles = Roles.MEDEWERKER)
    void medewerker_zietGeenImportlink() {
        tester.startPage(DossierAdministrationPage.class);

        assertThat(tester.getLastResponseAsString()).doesNotContain("Import dossiers");
    }

    /** Een geïmporteerde partner heeft niet met DigiD ingelogd; de identiteit is in het andere systeem vastgesteld. */
    @Test
    @WithMockUser(username = "beheerder", roles = Roles.BEHEER)
    void geimporteerdDossier_noemtGeenDigiDBijDePartners() {
        DossierImportResultaat resultaat = dossierImportService.importeer(dossierImportService.maakTemplate());

        tester.startPage(DossierDetailPage.class,
                DossierDetailPage.parametersVoor(resultaat.rijen().getFirst().dossierId()).set("tab", "partners"));

        assertThat(tester.getLastResponseAsString())
                .contains("Vastgesteld in het andere systeem")
                .doesNotContain("Ingelogd met DigiD");
    }
}
