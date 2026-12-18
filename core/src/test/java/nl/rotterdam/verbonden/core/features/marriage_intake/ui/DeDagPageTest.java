package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.verbonden.core.config.PlanningConfig;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateLocatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.Component;
import org.apache.wicket.util.tester.FormTester;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;

@Transactional
class DeDagPageTest extends BaseWicketTest {

    private static final String PAGE_BODY = "pageLayout:pageLayout_body:pageBody:pageBody_body:";

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Autowired
    private PlanningConfig planningConfig;

    @Autowired
    private Clock clock;

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void meldingIsVerborgenTotEenKaartWordtAangeklikt() {
        startPage(maakDossier(CeremonieSoort.GROOT));

        tester.assertInvisible(PAGE_BODY + "kaarten:nietBeschikbaarAlert");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void gekozenDatumKanViaDeZijbalkWordenGewist() {
        UUID dossierId = maakDossier(CeremonieSoort.GROOT);
        var gekozenSlot = marriageIntakeService.findAllBeschikbareSlots(dossierId).stream()
                .findFirst().orElseThrow();
        marriageIntakeService.slaAfspraakOp(dossierId, gekozenSlot.toLocalDate(), gekozenSlot.toLocalTime());
        startPage(dossierId);

        tester.assertContains("rd-keuzes-datum-verwijderen");
        String verwijderDatum = pad("verwijderDatum");
        tester.assertVisible(verwijderDatum);

        tester.executeAjaxEvent(verwijderDatum, "click");

        tester.assertComponentOnAjaxResponse(PAGE_BODY + "keuzesSidebar");
        assertThat(marriageIntakeService.findDatumTijdHuwelijk(dossierId)).isNull();
        assertThat(tester.getLastResponseAsString()).contains("Datum nog kiezen");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void kleineCeremonie_toontGeenLocatiekaart() {
        startPage(maakDossier(CeremonieSoort.KLEIN));

        tester.assertInvisible(PAGE_BODY + "kaarten");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void kleineCeremonie_toontGeenTrouwambtenaarkaart() {
        startPage(maakDossier(CeremonieSoort.KLEIN));

        tester.assertInvisible(PAGE_BODY + "kaarten");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void groteCeremonie_klikOpTrouwambtenaar_meldtDatKiezenNogNietMogelijkIs() {
        startPage(maakDossier(CeremonieSoort.GROOT));

        klikOp("babsLink");

        tester.assertVisible(PAGE_BODY + "kaarten:nietBeschikbaarAlert");
        tester.assertContains("Het kiezen van een trouwambtenaar is op dit moment nog niet mogelijk");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void groteCeremonie_klikOpLocatie_opentKeuzePagina() {
        LocalDate datum = LocalDate.now(clock).plusDays(planningConfig.getVanafDagen());
        ListLocatieDto vrijeLocatie = locationAdministrationService.findAllLocaties().stream()
                .filter(ListLocatieDto::vrijeLocatie)
                .findFirst().orElseThrow();
        locationAdministrationService.findBeschikbaarheden(vrijeLocatie.id())
                .forEach(b -> locationAdministrationService.deleteBeschikbaarheid(b.id()));
        locationAdministrationService.findNietBeschikbareDagen(vrijeLocatie.id())
                .forEach(d -> locationAdministrationService.deleteNietBeschikbareDag(d.id()));
        locationAdministrationService.createBeschikbaarheid(new CreateBeschikbaarheidDto(
                vrijeLocatie.id(), CeremonieSoort.GROOT, datum.getDayOfWeek(),
                LocalTime.of(9, 0), LocalTime.of(10, 0), 60, Bedrag.of("900.00"), datum, datum));
        long reguliereLocatieId = locationAdministrationService.create(new CreateLocatieDto(
                "Trouwzaal", null, null, null, false));
        locationAdministrationService.createBeschikbaarheid(new CreateBeschikbaarheidDto(
                reguliereLocatieId, CeremonieSoort.GROOT, datum.getDayOfWeek(),
                LocalTime.of(9, 0), LocalTime.of(10, 0), 60, Bedrag.of("123.45"), datum, datum));
        UUID dossierId = maakDossier(CeremonieSoort.GROOT);
        marriageIntakeService.kiesLocatie(dossierId, reguliereLocatieId);
        marriageIntakeService.slaAfspraakOp(dossierId, datum, LocalTime.of(9, 0));
        startPage(dossierId);

        klikOp("locatieLink");

        tester.assertRenderedPage(LocatieKiezenPage.class);
        tester.assertContains("Kies uw eigen locatie");
        tester.assertContains("Naam van de locatie");
        tester.assertContains("Adres van de locatie");
        tester.assertContains("Telefoonnummer van de locatie");
        String html = tester.getLastResponseAsString();
        assertThat(html)
                .contains("Contactpersoon (optioneel)")
                .doesNotContain("Mogelijkheden");
        String vrijeLocatieKaart = Jsoup.parse(html).select("section.rd-trouwlocatie:has(form)").text();
        assertThat(vrijeLocatieKaart)
                .contains("U mag ook trouwen of een partnerschap registreren")
                .contains("U betaalt tussen de 770,90 en 2.168,60 euro")
                .contains("U heeft hiervoor een locatieverklaring nodig");
        assertThat(html)
                .contains("€ 123,45")
                .contains("€ 900")
                .contains("123,45")
                .containsPattern("(?s)<button[^>]*class=\"[^\"]*utrecht-button--primary-action")
                .containsPattern("(?s)<a[^>]*class=\"utrecht-button utrecht-button--primary-action\"");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void locatiekaartToontVeiligeHtmlAfbeeldingEnInformatielink() {
        long locatieId = locationAdministrationService.create(new CreateLocatieDto(
                "Tuinzaal",
                "/assets/tuinzaal.jpg",
                "<p>Een <strong>mooie</strong> plek</p><script>alert('onveilig')</script>",
                "https://example.test/tuinzaal",
                false));
        LocalDate datum = LocalDate.now(clock).plusDays(planningConfig.getVanafDagen());
        locationAdministrationService.createBeschikbaarheid(new CreateBeschikbaarheidDto(
                locatieId, CeremonieSoort.GROOT, datum.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(9, 10),
                10, Bedrag.ZERO, datum, datum));
        startPage(maakDossier(CeremonieSoort.GROOT));

        klikOp("locatieLink");

        String html = tester.getLastResponseAsString();
        assertThat(html)
                .contains("<img")
                .contains("src=\"" + tester.getRequest().getContextPath() + "/assets/tuinzaal.jpg\"")
                .contains("<strong>mooie</strong>")
                .contains("href=\"https://example.test/tuinzaal\"")
                .contains("Meer informatie over deze locatie")
                .contains("Kies Tuinzaal")
                .contains("Terug naar De Dag")
                .doesNotContain("<script>")
                .doesNotContain("alert('onveilig')");
        org.jsoup.nodes.Element meerInfo = Jsoup.parse(html).selectFirst("a[href=https://example.test/tuinzaal]");
        assertThat(meerInfo).isNotNull();
        assertThat(meerInfo.attr("target")).isEqualTo("_blank");
        assertThat(meerInfo.attr("rel")).isEqualTo("noopener noreferrer");
        assertThat(meerInfo.select(".visually-hidden").text()).isEqualTo("(opent in nieuw venster)");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void vrijeLocatie_verplichteVeldenZijnNodigVoorOpslaan() {
        UUID dossierId = maakDossier(CeremonieSoort.GROOT);
        startPage(dossierId);
        klikOp("locatieLink");

        assertThat(Jsoup.parse(tester.getLastResponseAsString()).select("form input[required]"))
                .hasSize(3);
        FormTester form = formTester("vrijeTrouwlocatieForm");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("vrijeTrouwlocatieForm", "opslaan"));

        tester.assertRenderedPage(LocatieKiezenPage.class);
        assertThat(marriageIntakeService.findVrijeTrouwlocatie(dossierId)).isEmpty();

        form = formTester("vrijeTrouwlocatieForm");
        form.setValue(veld("vrijeTrouwlocatieForm", "naam"), "Tuinzaal");
        form.setValue(veld("vrijeTrouwlocatieForm", "adres"), "Straat 1, Rotterdam");
        form.setValue(veld("vrijeTrouwlocatieForm", "telefoonnummer"), "0101234567");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("vrijeTrouwlocatieForm", "opslaan"));

        tester.assertRenderedPage(DeDagPage.class);
        assertThat(marriageIntakeService.findByDossierId(dossierId).huwelijksLocatie()).isEqualTo("Tuinzaal");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void vrijeLocatie_ongeldigTelefoonnummer_toontFoutBijVerlatenVanHetVeld() {
        startPage(maakDossier(CeremonieSoort.GROOT));
        klikOp("locatieLink");

        FormTester form = formTester("vrijeTrouwlocatieForm");
        form.setValue(veld("vrijeTrouwlocatieForm", "telefoonnummer"), "+316304138411a");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.executeAjaxEvent(telefoonnummerVrijeLocatie(), "change");
        assertThat(tester.getLastResponseAsString()).contains("Geef een geldig telefoonnummer op");

        form = formTester("vrijeTrouwlocatieForm");
        form.setValue(veld("vrijeTrouwlocatieForm", "telefoonnummer"), "0101234567");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.executeAjaxEvent(telefoonnummerVrijeLocatie(), "change");
        assertThat(tester.getLastResponseAsString()).doesNotContain("Geef een geldig telefoonnummer op");
    }

    private Component telefoonnummerVrijeLocatie() {
        return ((RdFormFieldTextInput<?>) tester.getComponentFromLastRenderedPage(pad("telefoonnummer")))
                .getTextField();
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void kleineCeremonie_introNoemtDeGratisCeremonieEnDatumkiezer() {
        startPage(maakDossier(CeremonieSoort.KLEIN));

        tester.assertContains("U hebt gekozen voor een gratis ceremonie.");
        tester.assertContains("Die is altijd op maandagochtend in de Felicitatiezaal van het stadhuis.");
        tester.assertContains("De gemeente kiest de trouwambtenaar.");
        tester.assertContains("Kies hieronder een datum en tijd voor de ceremonie. Vul daarna de gegevens in van u en uw partner.");
        tester.assertContains("rods-date-picker");
        tester.assertInvisible(PAGE_BODY + "kaarten");
        tester.assertContainsNot("kleine ceremonie");
    }

    @ParameterizedTest
    @EnumSource(value = CeremonieSoort.class, names = {"KLEIN", "MIDDELGROOT"})
    @WithMockUser(username = "999990007", roles = "BURGER")
    void kleineEnMiddelgroteCeremonieTonenDirectDeDatumkiezer(CeremonieSoort soort) {
        startPage(maakDossier(soort));

        tester.assertVisible(PAGE_BODY + "datumKiezenPanel");
        tester.assertInvisible(PAGE_BODY + "kaarten");
        tester.assertInvisible(PAGE_BODY + "volgendeStapContainer");
        tester.assertContains("rods-date-picker");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void groteCeremonie_introLaatJullieZelfBeginnenBijHetBelangrijksteOnderdeel() {
        startPage(maakDossier(CeremonieSoort.GROOT));

        tester.assertContains("Begin bij het onderdeel dat u het belangrijkst vindt");
        tester.assertVisible(PAGE_BODY + "kaarten");
        tester.assertVisible(PAGE_BODY + "volgendeStapContainer");
        tester.assertInvisible(PAGE_BODY + "datumKiezenPanel");
        tester.assertContains("Kies uw datum en tijd");
        tester.assertContains("Kies uw trouwambtenaar");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void controlerenPaginaNoemtWatNogIngevuldMoetWorden_enLinktNaarDeJuisteStap() {
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);
        PageParameters params = new PageParameters();
        params.add("dossierId", dossierId.toString());
        zetNavigatieHeaders();
        tester.startPage(ControlerenPage.class, params);

        tester.assertContains("Kies een datum");
        tester.assertContains("Kies een trouwlocatie");
        tester.assertContains("Uw partner moet inloggen met een eigen DigiD.");
        tester.assertContains("Kies allebei welke achternaam jullie willen gaan gebruiken.");
        tester.assertContains("Vul de gegevens van uw getuigen in.");

        zetNavigatieHeaders();
        tester.clickLink(PAGE_BODY + "bevestigForm:nogNietCompleetHint:specifiek:onderdelen:5:link");

        tester.assertRenderedPage(DeGetuigenPage.class);
    }

    private void startPage(UUID dossierId) {
        PageParameters params = new PageParameters();
        params.add("dossierId", dossierId.toString());
        zetNavigatieHeaders();
        tester.startPage(DeDagPage.class, params);
        tester.assertRenderedPage(DeDagPage.class);
    }

    private void klikOp(String linkId) {
        zetNavigatieHeaders();
        tester.clickLink(PAGE_BODY + "kaarten:" + linkId);
    }

    /** Same-origin navigation headers, so the click passes the CSRF check. */
    private void zetNavigatieHeaders() {
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.addRequestHeader("sec-fetch-mode", "navigate");
    }

    /** Dossier van de ingelogde burger (zie {@code @WithMockUser}), zoals de intake het aanmaakt. */
    private UUID maakDossier(CeremonieSoort soort) {
        BurgerServiceNummer ingelogd = new BurgerServiceNummer(
                SecurityContextHolder.getContext().getAuthentication().getName());
        return marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, soort), null, ingelogd));
    }
}
