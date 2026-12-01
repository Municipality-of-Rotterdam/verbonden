package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import java.util.List;
import java.util.UUID;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.PersonFullName;
import nl.rotterdam.verbonden.core.features.babs_administration.application.BabsAdministrationService;
import nl.rotterdam.verbonden.core.features.babs_administration.domain.CreateBabsDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.BabsKeuzeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.*;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.util.tester.FormTester;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;

@Transactional
@WithMockUser(username = "999990007", roles = "BURGER")
class BabsKiezenPageTest extends BaseWicketTest {
    @Autowired private MarriageIntakeService intake;
    @Autowired private BabsAdministrationService administratie;
    @Autowired private BabsKeuzeService babs;
    @Autowired private DossierAdministrationService dossierAdministratie;

    @Test
    void paginaToontOokInactieveAmbtenaarEnBewaartEigenKeuze() {
        UUID dossier = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null,
                new BurgerServiceNummer("999990007")));
        long id = administratie.create(new CreateBabsDto(new PersonFullName("Unieke Ambtenaar"),
                "/images/foto.jpg", null, false, null, null, List.of()));
        administratie.create(new CreateBabsDto(new PersonFullName("Externe Ambtenaar"),
                "https://example.org/foto.jpg", null, false, null, null, List.of()));
        babs.wijzigAlsBurger(dossier, new BurgerServiceNummer("999990007"), new ChangeBabsVoorkeurenDto(false, List.of(id)));
        tester.startPage(DeDagPage.class, makeDossierPageParameters(dossier));
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        tester.clickLink(pad("babsLink"));
        tester.assertRenderedPage(BabsKiezenPage.class);
        assertThat(tester.getLastResponseAsString()).contains("Unieke Ambtenaar", "/images/foto.jpg", "Eerste keuze", "Externe Ambtenaar")
                .doesNotContain("https://example.org/foto.jpg");
        assertPaginaSerialiseerbaar();
        FormTester form = formTester("babsForm");
        form.select("eigen", 0);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        form.submit();
        tester.assertRenderedPage(DeDagPage.class);
        assertThat(babs.vindVoorkeuren(dossier).eigen()).isTrue();
        assertThat(babs.vindVoorkeuren(dossier).voorkeuren()).isEmpty();
        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossier));
        assertThat(tester.getLastResponseAsString()).contains("Eigen trouwambtenaar");
    }

    @Test
    void vreemdeBurgerKrijgtGeenToegang() {
        UUID dossier = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null,
                new BurgerServiceNummer("999990020")));
        tester.startPage(BabsKiezenPage.class, makeDossierPageParameters(dossier));
        tester.assertRenderedPage(DossierUitnodigingPage.class);
    }

    @Test
    void dubbeleVoorkeurenKrijgenEenMeldingEnWordenNietOpgeslagen() {
        UUID dossier = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null,
                new BurgerServiceNummer("999990007")));
        administratie.create(new CreateBabsDto(new PersonFullName("Ambtenaar Keuze"), null, null, false, null, null, List.of()));
        tester.startPage(BabsKiezenPage.class, makeDossierPageParameters(dossier));
        FormTester form = formTester("babsForm");
        form.select("eigen", 1);
        form.select("eerste", 0);
        form.select("tweede", 0);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        form.submit();
        tester.assertRenderedPage(BabsKiezenPage.class);
        tester.assertContains("verschillende trouwambtenaren");
        assertThat(babs.vindVoorkeuren(dossier).voorkeuren()).isEmpty();
    }

    @Test
    void keuzesBewarenEnOpControleEnZijbalkTonen() {
        UUID dossier = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null,
                new BurgerServiceNummer("999990007")));
        long eerste = administratie.create(new CreateBabsDto(new PersonFullName("Ambtenaar A"), null, null, false, null, null, List.of()));
        long tweede = administratie.create(new CreateBabsDto(new PersonFullName("Ambtenaar B"), null, null, true, null, null, List.of()));
        var choices = babs.vindAlleBabsen().stream().map(BabsKeuzeDto::id).toList();
        tester.startPage(BabsKiezenPage.class, makeDossierPageParameters(dossier));
        FormTester form = formTester("babsForm");
        form.select("eigen", 1);
        form.select("eerste", choices.indexOf(tweede));
        form.select("tweede", choices.indexOf(eerste));
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        form.submit();
        tester.assertRenderedPage(DeDagPage.class);
        assertThat(babs.vindVoorkeuren(dossier).voorkeuren()).extracting(BabsKeuzeDto::id).containsExactly(tweede, eerste);
        assertThat(tester.getLastResponseAsString()).contains("Ambtenaar B, Ambtenaar A");
        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossier));
        assertThat(tester.getLastResponseAsString()).contains("Ambtenaar B, Ambtenaar A");
    }

    @Test
    void verouderdFormulierOverschrijftGeenNieuweVoorkeur() {
        UUID dossier = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null,
                new BurgerServiceNummer("999990007")));
        tester.startPage(BabsKiezenPage.class, makeDossierPageParameters(dossier));
        FormTester form = formTester("babsForm");
        form.select("eigen", 0);
        babs.wijzigAlsMedewerker(dossier, new ChangeBabsVoorkeurenDto(true, List.of()));
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        form.submit();
        tester.assertRenderedPage(BabsKiezenPage.class);
        tester.assertContains("intussen gewijzigd");
        assertThat(babs.vindVoorkeuren(dossier).eigen()).isTrue();
    }

    @Test
    void verouderdFormulierNaAfsluitenWordtNetjesAfgehandeld() {
        UUID dossier = intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null,
                new BurgerServiceNummer("999990007")));
        tester.startPage(BabsKiezenPage.class, makeDossierPageParameters(dossier));
        FormTester form = formTester("babsForm");
        form.select("eigen", 0);
        dossierAdministratie.annuleer(dossier);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        form.submit();
        assertThat(babs.vindVoorkeuren(dossier).eigen()).isNull();
        assertThat(tester.getLastResponse().getStatus()).isLessThan(500);
    }
}
