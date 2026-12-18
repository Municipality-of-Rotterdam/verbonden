package nl.rotterdam.verbonden.core.features.dossier_import.ui;

import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierAdministrationPage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierDetailPage;
import nl.rotterdam.verbonden.core.features.dossier_import.application.DossierImportService;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.DossierImportResultaat;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.wicket.util.file.File;
import org.apache.wicket.util.tester.FormTester;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
class DossierImportPageTest extends BaseWicketTest {

    private static final String EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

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
        DossierImportResultaat resultaat = dossierImportService.importeer(metDossiernummer("IMPORT-0001"));

        tester.startPage(DossierDetailPage.class,
                DossierDetailPage.parametersVoor(resultaat.rijen().getFirst().dossierId()).set("tab", "partners"));

        assertThat(tester.getLastResponseAsString())
                .contains("Vastgesteld in het andere systeem")
                .doesNotContain("Ingelogd met DigiD");
    }

    /** Wie de template ongewijzigd controleert, ziet dat de voorbeeldrij wordt overgeslagen en kan niets importeren. */
    @Test
    @WithMockUser(username = "beheerder", roles = Roles.BEHEER)
    void controleVanDeTemplate_meldtDatDeVoorbeeldrijIsOvergeslagen() throws IOException {
        Path bestand = Path.of("target", "import-dossiers-template.xlsx");
        Files.write(bestand, dossierImportService.maakTemplate());
        try {
            tester.startPage(DossierImportPage.class);
            FormTester form = formTester("importForm");
            form.setFile(veld("importForm", "input"), new File(bestand.toFile()), EXCEL);
            tester.addRequestHeader("sec-fetch-site", "same-origin");
            form.submit(veld("importForm", "controleren"));

            tester.assertRenderedPage(DossierImportPage.class);
            assertThat(tester.getLastResponseAsString())
                    .contains("Overgeslagen: dit is de voorbeeldrij uit de template.")
                    .contains("Controle: 0 nieuwe dossiers")
                    .doesNotContain(">Importeren<");
        } finally {
            Files.deleteIfExists(bestand);
        }
    }

    private byte[] metDossiernummer(String dossiernummer) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(dossierImportService.maakTemplate()));
             ByteArrayOutputStream uit = new ByteArrayOutputStream()) {
            workbook.getSheet("Dossiers").getRow(1).getCell(0).setCellValue(dossiernummer);
            workbook.write(uit);
            return uit.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
