package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.InternationaleAkteTarief;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.application.TrouwboekjeAdministrationService;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.CreateTrouwboekjeDto;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.form.CheckBox;
import org.apache.wicket.markup.html.form.TextField;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.tester.FormTester;
import org.apache.wicket.util.tester.TagTester;
import org.apache.wicket.util.visit.IVisit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;

@Transactional
class ExtrasPageTest extends BaseWicketTest {

    private static final String INTERNATIONALE_AKTE_INTRO =
            "Gaat u uw huwelijksakte in het buitenland gebruiken? Kies dan een internationaal uittreksel. Dat is een korte versie van uw huwelijksakte, met uitleg in 10 talen: Nederlands, Engels, Frans, Duits, Spaans, Grieks, Italiaans, Portugees, Turks en Servo-Kroatisch.";

    private static final String PAGE_BODY = "pageLayout:pageLayout_body:pageBody:pageBody_body";
    private static final String FORM_PAD = PAGE_BODY + ":extrasForm";

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private TrouwboekjeAdministrationService trouwboekjeAdministrationService;

    @Test
    @WithMockUser(username = "999990007")
    void ringenUitwisselenToontDeJaEnNeeKeuzes() {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), null,
                        new BurgerServiceNummer("999990007")));

        tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));

        String html = tester.getLastResponseAsString();
        assertThat(html)
                .contains("Ringen uitwisselen")
                .contains("Wilt u tijdens de ceremonie een ring bij elkaar omdoen?")
                .contains("Ja")
                .contains("Nee")
                .contains("type=\"radio\"");
        assertThat(html).doesNotContain("Ringen uitwisselen tijdens ceremonie");
    }

    @Test
    @WithMockUser(username = "999990007")
    void trouwboekjeKiezen_slaatOpEnVerverstAlleenKeuzesEnSidebar() {
        long trouwboekjeId = trouwboekjeAdministrationService.create(new CreateTrouwboekjeDto(
                "Linnen trouwboekje", "Linnen", "/trouwboekjes/linnen.webp", Bedrag.of("42.50"), null, null));
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), null, new BurgerServiceNummer("999990007")));
        ExtrasPage page = tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));

        CheckBox keuze = page.visitChildren(CheckBox.class, (CheckBox checkBox, IVisit<CheckBox> visit) -> {
            if (checkBox.getMarkupId().equals("trouwboekje-" + trouwboekjeId)) {
                visit.stop(checkBox);
            }
        });
        String formPad = "pageLayout:pageLayout_body:pageBody:pageBody_body:extrasForm";
        Component trouwboekjeSection = page.get(formPad + ":trouwboekjeSection");
        FormTester formTester = tester.newFormTester(formPad, false);
        formTester.setValue(keuze, "true");
        tester.executeAjaxEvent(keuze, "change");

        // Geen volledige page-redirect (die liet de pagina naar boven springen), maar een gedeeltelijke ajax-update
        tester.assertRenderedPage(ExtrasPage.class);
        tester.assertComponentOnAjaxResponse(page.keuzesSidebar);
        tester.assertComponentOnAjaxResponse(trouwboekjeSection);
        assertThat(tester.getLastResponseAsString()).contains("Linnen trouwboekje");
        assertThat(marriageIntakeService.findExtrasSelecties(dossierId).trouwboekjeId()).isEqualTo(trouwboekjeId);
    }

    @Test
    @WithMockUser(username = "999990007")
    void kleinHuwelijk_toontInternationaleAkteOptie() {
        assertInternationaleAkteZichtbaarVoor(CeremonieSoort.KLEIN, new BurgerServiceNummer("999990007"));
    }

    @Test
    @WithMockUser(username = "999990019")
    void middelgrootHuwelijk_toontInternationaleAkteOptie() {
        assertInternationaleAkteZichtbaarVoor(CeremonieSoort.MIDDELGROOT, new BurgerServiceNummer("999990019"));
    }

    @Test
    @WithMockUser(username = "999990020")
    void grootHuwelijk_toontInternationaleAkteOptie() {
        assertInternationaleAkteZichtbaarVoor(CeremonieSoort.GROOT, new BurgerServiceNummer("999990020"));
    }

    @Test
    @WithMockUser(username = "999990202")
    void geregistreerdPartnerschap_toontGeenInternationaleAkteOptie() {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.GEREGISTREERD_PARTNERSCHAP, huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT), null, new BurgerServiceNummer("999990202")));

        tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));

        tester.assertRenderedPage(ExtrasPage.class);
        assertThat(tester.getLastResponseAsString()).doesNotContain(INTERNATIONALE_AKTE_INTRO);
    }

    @Test
    @WithMockUser(username = "999990020")
    void extraOptiesHebbenConsistenteKaartenEnPrijsStaatRechtsUitgelijnd() {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT), null,
                        new BurgerServiceNummer("999990020")));

        tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));

        String html = tester.getLastResponseAsString();
        assertThat(html.split("rd-extra-sectie card mb-4 p-4", -1)).hasSize(5);
        assertThat(html).contains("rd-intake-content--unbordered");
        assertThat(html.indexOf("Volgende stap"))
                .isGreaterThan(html.lastIndexOf("rd-extra-sectie card mb-4 p-4"));
        assertThat(html)
                .contains("rd-trouwboekje-keuzes")
                .contains("rd-extra-keuze-item d-flex align-items-center justify-content-between flex-wrap gap-2");
    }

    @Test
    @WithMockUser(username = "999990020")
    void aantalBezoekersToontMinimumEnMaximumVanDeCeremonie() {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT), null,
                        new BurgerServiceNummer("999990020")));

        tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));

        assertThat(tester.getLastResponseAsString())
                .contains("Dat zijn er minimaal 6 en maximaal 16. U, uw partner, de getuigen en eventueel de tolk tellen mee.")
                .doesNotContain("{0}");
    }

    @Test
    @WithMockUser(username = "999990020")
    void aantalBezoekersIsTekstveldMetNumeriekToetsenbordZonderStepper() {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT), null,
                        new BurgerServiceNummer("999990020")));

        tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));

        TagTester veld = TagTester.createTagByAttribute(tester.getLastResponseAsString(), "inputmode", "numeric");
        assertThat(veld).isNotNull();
        assertThat(veld.getAttribute("type")).isEqualTo("text");
    }

    @ParameterizedTest
    @CsvSource({"NEDERLANDS, 4", "ANDERS, 5"})
    @WithMockUser(username = "999990007")
    void kleineCeremonieToontVastAantalEnGaatVerderZonderInvoer(CeremonieTaal taal, int aantal) {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), null,
                        new BurgerServiceNummer("999990007")));
        marriageIntakeService.slaTaalOp(dossierId, taal);
        tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));

        tester.assertInvisible(FORM_PAD + ":bezoekersSection:aantalBezoekersInput");
        if ( taal != CeremonieTaal.ANDERS ) {
            assertThat(tester.getLastResponseAsString())
                 .contains("Alleen u, uw partner en uw 2 getuigen kunnen naar de ceremonie komen.")
                 .doesNotContain("Hoeveel mensen komen er naar de ceremonie?");
        } else {
            assertThat(tester.getLastResponseAsString())
                    .contains("Alleen u, uw partner, uw 2 getuigen en de tolk kunnen naar de ceremonie komen.")
                    .doesNotContain("Hoeveel mensen komen er naar de ceremonie?");
        }
        FormTester formTester = tester.newFormTester(FORM_PAD, false);
        tester.getRequest().setHeader("Origin", "http://localhost");
        formTester.submitLink(PAGE_BODY + ":volgendeStapContainer:volgendeStap", true);

        tester.assertRenderedPage(ControlerenPage.class);
        assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers()).isEqualTo(aantal);
    }

    @Test
    @WithMockUser(username = "999990007")
    void oudeExtrasPaginaOverschrijftGewijzigdeTolkkeuzeNiet() {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), null,
                        new BurgerServiceNummer("999990007")));
        marriageIntakeService.slaTaalOp(dossierId, CeremonieTaal.NEDERLANDS);
        tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));
        marriageIntakeService.slaTaalOp(dossierId, CeremonieTaal.ANDERS);

        FormTester formTester = tester.newFormTester(FORM_PAD, false);
        tester.getRequest().setHeader("Origin", "http://localhost");
        formTester.submitLink(PAGE_BODY + ":volgendeStapContainer:volgendeStap", true);

        tester.assertRenderedPage(ControlerenPage.class);
        assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers()).isEqualTo(5);
    }

    @ParameterizedTest(name = "{0}: {1} bezoekers geldig = {2}")
    @CsvSource({
            "MIDDELGROOT, 5, false",
            "MIDDELGROOT, 6, true",
            "MIDDELGROOT, 16, true",
            "MIDDELGROOT, 17, false",
            "GROOT, 5, false",
            "GROOT, 6, true"})
    @WithMockUser(username = "999990007")
    void aantalBezoekersValideertMinimumEnMaximumVanDeCeremonie(CeremonieSoort soort, int aantal, boolean geldig) {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, soort), null,
                        new BurgerServiceNummer("999990007")));
        tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));

        TextField<?> veld = tester.getLastRenderedPage().visitChildren(TextField.class,
                (TextField<?> tf, IVisit<TextField<?>> visit) -> {
                    if (tf.getInputName().toLowerCase().contains("aantalbezoekers")) {
                        visit.stop(tf);
                    }
                });
        tester.getRequest().getPostParameters().setParameterValue(veld.getInputName(), String.valueOf(aantal));
        veld.inputChanged();
        veld.validate();

        assertThat(veld.isValid()).isEqualTo(geldig);
    }

    @ParameterizedTest(name = "aantal bezoekers \"{0}\" blokkeert de volgende stap")
    @CsvSource(value = {"''", "5", "17", "abc"})
    @WithMockUser(username = "999990007")
    void volgendeStapBlijftOpExtrasZonderGeldigAantalBezoekers(String aantal) {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT), null,
                        new BurgerServiceNummer("999990007")));
        tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));

        klikVolgendeStapMetAantalBezoekers(aantal);

        tester.assertRenderedPage(ExtrasPage.class);
        assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers()).isNull();
        assertThat(marriageIntakeService.findByDossierId(dossierId).extrasDoorlopen()).isFalse();
    }

    @Test
    @WithMockUser(username = "999990007")
    void volgendeStapSlaatGeldigAantalBezoekersOpEnGaatNaarControleren() {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT), null,
                        new BurgerServiceNummer("999990007")));
        tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));

        klikVolgendeStapMetAantalBezoekers("6");

        tester.assertRenderedPage(ControlerenPage.class);
        assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers()).isEqualTo(6);
        assertThat(marriageIntakeService.findByDossierId(dossierId).extrasDoorlopen()).isTrue();
    }

    private void klikVolgendeStapMetAantalBezoekers(String aantal) {
        TextField<?> veld = tester.getLastRenderedPage().visitChildren(TextField.class,
                (TextField<?> tf, IVisit<TextField<?>> visit) -> {
                    if (tf.getInputName().toLowerCase().contains("aantalbezoekers")) {
                        visit.stop(tf);
                    }
                });
        FormTester formTester = tester.newFormTester(FORM_PAD, false);
        formTester.setValue(veld, aantal);
        // Zoals een browser: anders weigert Wicket's CSRF-bescherming de POST.
        tester.getRequest().setHeader("Origin", "http://localhost");
        formTester.submitLink(PAGE_BODY + ":volgendeStapContainer:volgendeStap", true);
    }

    private void assertInternationaleAkteZichtbaarVoor(CeremonieSoort ceremonieSoort, BurgerServiceNummer bsn) {
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, ceremonieSoort), null, bsn));

        tester.startPage(ExtrasPage.class, new PageParameters().add("dossierId", dossierId.toString()));

        tester.assertRenderedPage(ExtrasPage.class);
        assertThat(tester.getLastResponseAsString()).contains(INTERNATIONALE_AKTE_INTRO);
        assertThat(tester.getLastResponseAsString()).contains("Internationaal uittreksel");
        tester.assertLabel("pageLayout:pageLayout_body:pageBody:pageBody_body:extrasForm:internationaleAkteSection:internationaleAktePrijs",
                InternationaleAkteTarief.prijsOp(LocalDate.now()).format());
    }
}
