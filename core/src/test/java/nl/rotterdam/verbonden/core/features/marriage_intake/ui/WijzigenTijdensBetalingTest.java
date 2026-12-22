package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.GetuigeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.application.TrouwboekjeAdministrationService;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.CreateTrouwboekjeDto;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.TestOnlineBetaalService;
import org.apache.wicket.Component;
import org.apache.wicket.ajax.form.AjaxFormComponentUpdatingBehavior;
import org.apache.wicket.markup.html.form.CheckBox;
import org.apache.wicket.markup.html.form.FormComponent;
import org.apache.wicket.util.visit.IVisit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * De burger heeft op "Bevestig en betaal" geklikt, maar de betaling niet afgemaakt: die loopt nog. Gaat hij terug
 * naar een stap en wijzigt hij iets, dan bewaart Verbonden dat niet. De burger krijgt dan geen foutpagina, maar de
 * wachtpagina met een melding.
 */
@Transactional
@WithMockUser(username = "999990020")
class WijzigenTijdensBetalingTest extends BaseWicketTest {

    private static final String PAGE_BODY = "pageLayout:pageLayout_body:pageBody:pageBody_body";
    private static final String MELDING = "Uw wijziging is niet bewaard. Er loopt nog een betaling.";

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private TrouwboekjeAdministrationService trouwboekjeAdministrationService;

    @Autowired
    private TestOnlineBetaalService betaalprovider;

    @AfterEach
    void resetBetaalprovider() {
        betaalprovider.reset();
    }

    @Test
    void trouwboekjeAanvinken_toontDeWachtpaginaMetMelding() {
        long trouwboekjeId = trouwboekjeAdministrationService.create(new CreateTrouwboekjeDto(
                "Linnen trouwboekje", "Linnen", "/trouwboekjes/linnen.webp", Bedrag.of("42.50"), null, null));
        UUID dossierId = dossierMetLopendeBetaling();
        tester.startPage(ExtrasPage.class, makeDossierPageParameters(dossierId));

        CheckBox keuze = tester.getLastRenderedPage().visitChildren(CheckBox.class,
                (CheckBox checkBox, IVisit<CheckBox> visit) -> {
                    if (checkBox.getMarkupId().equals("trouwboekje-" + trouwboekjeId)) {
                        visit.stop(checkBox);
                    }
                });
        tester.newFormTester(PAGE_BODY + ":extrasForm", false).setValue(keuze, "true");
        tester.executeAjaxEvent(keuze, "change");

        assertWachtpaginaMetMelding();
        assertPaginaSerialiseerbaar();
        assertThat(marriageIntakeService.findExtrasSelecties(dossierId).trouwboekjeId()).isNull();

        // De melding is eenmalig: na een refresh van de pagina is hij weg
        tester.startPage(tester.getLastRenderedPage());
        tester.assertRenderedPage(BetalingRetourPage.class);
        tester.assertInvisible(PAGE_BODY + ":wijzigingGeweigerd");
    }

    @Test
    void extrasVolgendeStap_toontDeWachtpaginaMetMelding() {
        UUID dossierId = dossierMetLopendeBetaling();
        tester.startPage(ExtrasPage.class, makeDossierPageParameters(dossierId));

        tester.getRequest().setHeader("Origin", "http://localhost");
        tester.newFormTester(PAGE_BODY + ":extrasForm", false)
                .submitLink(PAGE_BODY + ":volgendeStapContainer:volgendeStap", true);

        assertWachtpaginaMetMelding();
        assertThat(marriageIntakeService.findByDossierId(dossierId).extrasDoorlopen()).isFalse();
    }

    @Test
    void getuigeWijzigen_toontDeWachtpaginaMetMelding() {
        UUID dossierId = dossierMetLopendeBetaling();
        tester.startPage(DeGetuigenPage.class, makeDossierPageParameters(dossierId));

        FormComponent<?> naam = tester.getLastRenderedPage().visitChildren(FormComponent.class,
                (FormComponent<?> component, IVisit<FormComponent<?>> visit) -> {
                    if (component.getPageRelativePath().contains("getuigen:0:getuigeForm")) {
                        visit.stop(component);
                    }
                });
        tester.getRequest().getPostParameters().setParameterValue(naam.getInputName(), "Jan Jansen");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.executeBehavior(naam.getBehaviors(AjaxFormComponentUpdatingBehavior.class).getFirst());

        assertWachtpaginaMetMelding();
        assertThat(marriageIntakeService.findGetuigen(dossierId))
                .extracting(GetuigeDto::naam)
                .containsExactly("Kwik van Willegenburgh", "Kwek van Willegenburgh");
    }

    @Test
    void contactgegevensWijzigen_toontDeWachtpaginaMetMelding() {
        UUID dossierId = dossierMetLopendeBetaling();
        startJullieGegevensPage(dossierId);

        FormComponent<?> telefoonnummer = (FormComponent<?>) tester.getComponentFromLastRenderedPage(PAGE_BODY
                + ":partnerKaarten:partnerCards:0:contactGegevensForm:telefoonnummerInput:input-container:control");
        tester.getRequest().getPostParameters().setParameterValue(telefoonnummer.getInputName(), "0612345999");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.executeBehavior(telefoonnummer.getBehaviors(AjaxFormComponentUpdatingBehavior.class).getFirst());

        assertWachtpaginaMetMelding();
        assertThat(marriageIntakeService.findPartnerGegevens(dossierId))
                .extracting(PartnerGegevensDto::telefoonnummer)
                .doesNotContain(new Telefoonnummer("0612345999"));
    }

    @Test
    void achternaamKiezen_toontDeWachtpaginaMetMelding() {
        UUID dossierId = dossierMetLopendeBetaling();
        startJullieGegevensPage(dossierId);

        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.executeAjaxEvent(PAGE_BODY
                + ":partnerKaarten:partnerCards:0:naamKiezenDialog:naamKiezenForm:bevestigButton", "click");

        assertWachtpaginaMetMelding();
    }

    @Test
    void datumBevestigen_toontDeWachtpaginaMetMelding() {
        UUID dossierId = dossierMetLopendeBetaling();
        tester.startPage(DatumKiezenPage.class, makeDossierPageParameters(dossierId));

        tester.getRequest().setHeader("Origin", "http://localhost");
        formTester("datumKiezenForm").submit();

        assertWachtpaginaMetMelding();
    }

    @Test
    void datumWissenInDeZijbalk_toontDeWachtpaginaMetMelding() {
        UUID dossierId = dossierMetLopendeBetaling();
        tester.startPage(DeDagPage.class, makeDossierPageParameters(dossierId));

        tester.executeAjaxEvent(pad("verwijderDatum"), "click");

        assertWachtpaginaMetMelding();
        assertThat(marriageIntakeService.findDatumTijdHuwelijk(dossierId)).isNotNull();
    }

    @Test
    void ceremonieKiezen_toontDeWachtpaginaMetMelding() {
        UUID dossierId = dossierMetLopendeBetaling();
        DossierSamenvattingDto voor = marriageIntakeService.findByDossierId(dossierId);
        tester.startPage(MarriageIntakePage.class, makeDossierPageParameters(dossierId));

        Component kiesButton = tester.getLastRenderedPage().visitChildren(
                (Component component, IVisit<Component> visit) -> {
                    if (component.getId().equals("kiesButton") && component.isEnabled()) {
                        visit.stop(component);
                    }
                });
        tester.getRequest().setHeader("Origin", "http://localhost");
        formTester("form").submit(kiesButton.getPageRelativePath().substring((PAGE_BODY + ":form:").length()));

        assertWachtpaginaMetMelding();
        assertThat(marriageIntakeService.findByDossierId(dossierId).huwelijkstypeTitel())
                .isEqualTo(voor.huwelijkstypeTitel());
    }

    /** Een compleet dossier waarvoor de burger op "Bevestig en betaal" heeft geklikt, zonder de betaling af te maken. */
    private UUID dossierMetLopendeBetaling() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        tester.startPage(ControlerenPage.class, makeDossierPageParameters(dossierId));
        // Zoals een browser: anders weigert Wicket's CSRF-bescherming de POST.
        tester.getRequest().setHeader("Origin", "http://localhost");
        tester.newFormTester(PAGE_BODY + ":bevestigForm").submit("bevestigButton");
        assertThat(betaalprovider.opdrachten()).hasSize(1);
        return dossierId;
    }

    private void startJullieGegevensPage(UUID dossierId) {
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
        tester.startPage(JullieGegevensPage.class, makeDossierPageParameters(dossierId));
        tester.assertRenderedPage(JullieGegevensPage.class);
    }

    private void assertWachtpaginaMetMelding() {
        tester.assertRenderedPage(BetalingRetourPage.class);
        tester.assertVisible(PAGE_BODY + ":wijzigingGeweigerd");
        tester.assertContains(MELDING);
        tester.assertContains("Uw betaling is in behandeling");
    }
}
