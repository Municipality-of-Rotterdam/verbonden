package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import org.apache.wicket.markup.html.form.CheckBox;
import org.apache.wicket.markup.html.form.TextField;
import org.apache.wicket.util.visit.IVisit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class DossierAdministrationPageTest extends BaseWicketTest {

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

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
