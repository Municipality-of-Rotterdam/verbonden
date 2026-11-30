package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import java.util.List;
import java.util.UUID;
import nl.rotterdam.verbonden.core.domain.PersonFullName;
import nl.rotterdam.verbonden.core.features.babs_administration.application.BabsAdministrationService;
import nl.rotterdam.verbonden.core.features.babs_administration.domain.CreateBabsDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.BabsKeuzeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.ChangeBabsVoorkeurenDto;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class DossierBabsUpdatePageTest extends BaseWicketTest {
    @Autowired private CompleetDossierTestData testData;
    @Autowired private BabsAdministrationService administratie;
    @Autowired private BabsKeuzeService babs;
    @Autowired private MarriageIntakeService intake;

    @Test
    void beheerToontAlleBabsenEnReguliereToewijzingBijKlein() {
        UUID dossier = testData.maakConceptDossier();
        long id = administratie.create(new CreateBabsDto(new PersonFullName("Niet Actieve Ambtenaar"), null,
                null, false, null, null, List.of()));
        babs.wijsToe(dossier, id, false, babs.vindVoorkeuren(dossier).versie());
        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossier));
        assertThat(tester.getLastResponseAsString()).contains("Niet Actieve Ambtenaar");
        tester.startPage(DossierBabsUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossier));
        assertThat(tester.getLastResponseAsString()).contains("Niet Actieve Ambtenaar").doesNotContain("Eigen trouwambtenaar</option>");
        tester.assertInvisible(pad("voorkeurenForm"));
        assertPaginaSerialiseerbaar();
    }

    @Test
    void beheerSlaatEigenKeuzeEnToewijzingAfzonderlijkOp() {
        UUID dossier = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null,
                CompleetDossierTestData.BSN_PARTNER_1));
        tester.startPage(DossierBabsUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossier));
        var voorkeuren = formTester("voorkeurenForm");
        voorkeuren.select("eigen", 0);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        voorkeuren.submit();
        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(babs.vindVoorkeuren(dossier).eigen()).isTrue();
        tester.startPage(DossierBabsUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossier));
        var toewijzing = formTester("toewijzingForm");
        toewijzing.select("toegewezen", babs.vindAlleBabsen().size());
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        toewijzing.submit();
        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(babs.vindVoorkeuren(dossier).toegewezenEigen()).isTrue();
    }

    @Test
    void beheerWeigertDubbeleVoorkeuren() {
        UUID dossier = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null,
                CompleetDossierTestData.BSN_PARTNER_1));
        administratie.create(new CreateBabsDto(new PersonFullName("Test Ambtenaar"), null, null, false, null, null, List.of()));
        tester.startPage(DossierBabsUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossier));
        var formulier = formTester("voorkeurenForm");
        formulier.select("eigen", 1);
        formulier.select("eerste", 0);
        formulier.select("tweede", 0);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        formulier.submit();
        tester.assertRenderedPage(DossierBabsUpdatePage.class);
        tester.assertContains("verschillende trouwambtenaren");
        assertThat(babs.vindVoorkeuren(dossier).voorkeuren()).isEmpty();
    }

    @Test
    void beheerWijstInactieveAmbtenaarToeAanKleinDossier() {
        UUID dossier = testData.maakConceptDossier();
        long id = administratie.create(new CreateBabsDto(new PersonFullName("Ambtenaar Inactief"), null, null,
                false, null, null, List.of()));
        var choices = babs.vindAlleBabsen().stream().map(b -> b.id()).toList();
        tester.startPage(DossierBabsUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossier));
        var formulier = formTester("toewijzingForm");
        formulier.select("toegewezen", choices.indexOf(id));
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        formulier.submit();
        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(babs.vindVoorkeuren(dossier).toegewezen().id()).isEqualTo(id);
    }

    @Test
    void verouderdBeheerformulierWordtGeweigerd() {
        UUID dossier = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null,
                CompleetDossierTestData.BSN_PARTNER_1));
        tester.startPage(DossierBabsUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossier));
        var formulier = formTester("voorkeurenForm");
        formulier.select("eigen", 0);
        babs.wijzigAlsMedewerker(dossier, new ChangeBabsVoorkeurenDto(false, List.of()));
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        formulier.submit();
        tester.assertRenderedPage(DossierBabsUpdatePage.class);
        tester.assertContains("intussen gewijzigd");
        assertThat(babs.vindVoorkeuren(dossier).eigen()).isFalse();
    }

    @Test
    void verouderdeLegeToewijzingWistGeenNieuweToewijzing() {
        UUID dossier = testData.maakConceptDossier();
        long id = administratie.create(new CreateBabsDto(new PersonFullName("Nieuwe Ambtenaar"), null, null,
                false, null, null, List.of()));
        tester.startPage(DossierBabsUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossier));
        var formulier = formTester("toewijzingForm");
        babs.wijsToe(dossier, id, false, babs.vindVoorkeuren(dossier).versie());
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        formulier.submit();
        tester.assertRenderedPage(DossierBabsUpdatePage.class);
        tester.assertContains("toewijzing is intussen gewijzigd");
        assertThat(babs.vindVoorkeuren(dossier).toegewezen().id()).isEqualTo(id);
    }
}
