package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import org.apache.wicket.markup.html.form.CheckBox;
import org.apache.wicket.extensions.markup.html.repeater.data.table.DataTable;
import org.apache.wicket.markup.html.form.TextField;
import org.apache.wicket.util.visit.IVisit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class DossierAdministrationPageTest extends BaseWicketTest {

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Test
    void ingediendDossier_toontEenStatusEnGeenBeoordelingsacties() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.dienIn(dossierId);

        startPageMetZoekterm(dossierId.toString());
        assertThat(tester.getLastResponseAsString()).contains("Ingediend")
                .doesNotContain("Werkstatus", "Accepteren", "Afwijzen");
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
        assertThat(selectie().isEnabled()).isTrue();
    }

    @Test
    void conceptDossier_toontGeenActies() {
        UUID dossierId = testData.maakConceptDossier();

        startPageMetZoekterm(dossierId.toString());

        assertThat(tester.getLastResponseAsString()).contains("Concept")
                .doesNotContain("Werkstatus", "Accepteren", "Afwijzen");
        assertThat(selectie().isEnabled()).isFalse();
    }

    @Test
    void overzichtToontPartnernamenEnZoektNogOpBsnZonderActiesTeTonen() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.dienIn(dossierId);

        startPageMetZoekterm("999990020");

        String response = tester.getLastResponseAsString();
        String tableRows = response.substring(response.indexOf("<tbody>"), response.indexOf("</tbody>"));
        assertThat(response)
                .contains("Pieter Jansen")
                .contains("Chavéliën Dëhlano")
                .contains("Ingediend")
                .doesNotContain("Accepteren")
                .doesNotContain("Afwijzen");
        assertThat(tableRows).doesNotContain("999990020").doesNotContain("999990032");
    }

    @Test
    void overzichtToontOpAllePaginasSamenElkDossierPreciesEenKeer() {
        // Zorg dat de laatste pagina 7 dossiers heeft: 7 deelt de offset van die pagina niet.
        // Annuleer elk conceptdossier meteen: anders geeft de volgende aanvraag van dezelfde partner
        // hetzelfde actieve dossier terug en groeit het aantal niet.
        while (dossierAdministrationService.count("", null) < 21 || dossierAdministrationService.count("", null) % 20 != 7) {
            dossierAdministrationService.annuleer(testData.maakConceptDossier());
        }
        long aantal = dossierAdministrationService.count("", null);

        DossierAdministrationPage page = tester.startPage(DossierAdministrationPage.class);
        DataTable<?, ?> tabel = page.visitChildren(DataTable.class, (DataTable<?, ?> t, IVisit<DataTable<?, ?>> visit) -> visit.stop(t));
        List<String> getoond = new ArrayList<>();
        for (long pagina = 0; pagina < tabel.getPageCount(); pagina++) {
            tabel.setCurrentPage(pagina);
            tester.startPage(page);
            getoond.addAll(dossiernummers(tester.getLastResponseAsString()));
        }

        assertThat(getoond).hasSize((int) aantal).doesNotHaveDuplicates();
    }

    private static List<String> dossiernummers(String html) {
        Matcher matcher = Pattern.compile(">(vb-[0-9]{4}-[a-z]{3}-[0-9]+)<").matcher(html);
        List<String> ids = new ArrayList<>();
        while (matcher.find()) {
            ids.add(matcher.group(1));
        }
        return ids;
    }

    private void startPageMetZoekterm(String zoekterm) {
        DossierAdministrationPage page = tester.startPage(DossierAdministrationPage.class);
        page.visitChildren(TextField.class, (TextField<?> veld, IVisit<Void> visit) -> {
            veld.setDefaultModelObject(zoekterm);
            visit.stop();
        });
        tester.startPage(page);
    }

    private CheckBox selectie() {
        return tester.getLastRenderedPage().visitChildren(CheckBox.class, (CheckBox component, IVisit<CheckBox> visit) -> {
            if (component.getId().equals("selecteer")) {
                visit.stop(component);
            }
        });
    }
}
