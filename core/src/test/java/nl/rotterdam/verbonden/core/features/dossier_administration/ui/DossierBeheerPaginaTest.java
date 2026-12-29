package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.domain.BuitenlandsPersoonsnummer;
import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldSelect;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.domain.Postcode;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBalieDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBijlageType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.InzageActie;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PersoonsgegevensDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierInzageRepository;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.application.MarriageTypeAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ChangeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ListMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.ui.MarriageTypeUpdatePage;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import org.apache.wicket.Component;
import org.apache.wicket.feedback.FeedbackMessage;
import org.apache.wicket.util.file.File;
import org.apache.wicket.util.tester.FormTester;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.client.ExchangeResult;
import org.springframework.transaction.annotation.Transactional;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierOverzichtDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;

@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class DossierBeheerPaginaTest extends BaseWicketTest {

    private static final BurgerServiceNummer BSN_PARTNER_1 = new BurgerServiceNummer("999990007");

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Autowired
    private MarriageTypeAdministrationService marriageTypeAdministrationService;


    @Autowired
    private DossierInzageRepository dossierInzageRepository;

    @Autowired
    private CompleetDossierTestData testData;

    @TempDir
    private Path tempDir;

    @Test
    void detailPagina_toontAlleGegevensEnLegtInzageVast() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();

        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString())
                .contains("rd-dossier-samenvatting")
                .contains("aria-label=\"Dossieronderdelen\"")
                .contains("Ceremonie en datum/tijd", "Partners", "Getuigen", "Extra&#039;s en kosten", "Bestanden",
                        "Communicatie", "Notities")
                .contains("?tab=partners")
                .contains("?tab=notities")
                .doesNotContain("onclick=")
                .contains("Balie")
                .contains("Klein")
                // Het slottarief is wat het paar betaalt; de prijs van het huwelijkstype is alleen een vanaf-prijs
                .contains("Kosten trouwlocatie")
                .doesNotContain("Prijs ceremonie");
        assertThat(dossierInzageRepository.findMedewerkers(dossierId, InzageActie.DOSSIER_BEKEKEN))
                .isNotEmpty();

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.PARTNERS));

        assertThat(tester.getLastResponseAsString())
                .contains("Van Muiswinkel")
                .contains("999990007")
                .contains("Smith")
                .contains("123-45-6789")
                .contains("Persoonsnummer (paspoort)")
                .contains("Gecontroleerd door medewerker");

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.BESTANDEN));

        assertThat(tester.getLastResponseAsString())
                .contains("class=\"ams-dialog\"")
                .contains("rd-bijlage-upload")
                .contains("Bijlage toevoegen");
    }

    @Test
    void detailPagina_conceptDossier_toontWatErNogOntbreektMetLinksOmHetInTeVullen() {
        UUID dossierId = testData.maakConceptDossier();

        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        assertThat(tester.getLastResponseAsString())
                .contains("Dit ontbreekt nog:")
                .contains("De datum en tijd zijn nog niet gekozen.")
                .contains("Partner 2 is nog niet aan het dossier gekoppeld.")
                .contains("Nog niet beide partners hebben hun achternaam gekozen.")
                .contains("De gegevens van de getuigen zijn nog niet compleet.")
                .doesNotContain("De taal van de ceremonie is nog niet gekozen.")
                .doesNotContain("De trouwlocatie is nog niet gekozen.");

        Element ontbrekend = Jsoup.parse(tester.getLastResponseAsString()).selectFirst("p:contains(Dit ontbreekt nog) + ul");
        assertThat(ontbrekend).isNotNull();
        assertThat(ontbrekend.select("a").eachAttr("href"))
                .anySatisfy(href -> assertThat(href).endsWith(dossierId + "/datum"))
                .anySatisfy(href -> assertThat(href).endsWith(dossierId + "/getuigen"))
                .anySatisfy(href -> assertThat(href).contains("tab=partners"));
    }

    @Test
    void detailPagina_compleetDossier_toontGeenOntbrekendeOnderdelen() {
        UUID dossierId = testData.maakCompleetDossier();

        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        assertThat(tester.getLastResponseAsString()).doesNotContain("Dit ontbreekt nog:");
    }

    @Test
    void detailPagina_toontAlleenDeGekozenTab() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.NOTITIES));

        tester.assertRenderedPage(DossierDetailPage.class);
        String response = tester.getLastResponseAsString();
        assertThat(response)
                .contains("<h2>Notities</h2>")
                .doesNotContain("<h2>Ceremonie</h2>")
                .doesNotContain("<h2>Bestanden</h2>");
        assertThat(response.substring(response.indexOf("?tab=notities")).split(">", 2)[0])
                .contains("aria-current=\"page\"");
        assertPaginaSerialiseerbaar();
    }

    @Test
    void detailPagina_onbekendeTab_toontDeEersteTab() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId).set(DossierBeheerBasePage.TAB, "bestaatniet"));

        tester.assertRenderedPage(DossierDetailPage.class);
        tester.assertContains("<h2>Ceremonie</h2>");
    }

    @Test
    void getuigenPagina_biedtVasteLijstMetNederlandseLandenAan() {
        UUID dossierId = testData.maakCompleetDossier();

        tester.startPage(DossierGetuigenUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        assertThat(tester.getLastResponseAsString())
                .contains(">Nederland</option>")
                .contains(">Duitsland</option>")
                .doesNotContain("wicket:id=\"land\" type=\"text\"");
    }

    @Test
    void json_bevatAlleGegevensEnLegtInzageVast() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        tester.assertContains("href=\"./" + dossierId + "/json\"");
        int inzagesVoor = dossierInzageRepository.findMedewerkers(dossierId, InzageActie.DOSSIER_BEKEKEN).size();

        tester.executeUrl("beheer/dossiers/" + dossierId + "/json");

        assertThat(tester.getLastResponse().getContentType()).startsWith("application/json");
        assertThat(tester.getLastResponseAsString())
                .contains("\"dossierId\" : \"" + dossierId + "\"")
                // Value types als hun waarde, niet als {"value": ...}
                .contains("\"bsn\" : \"999990007\"")
                .contains("\"buitenlandsPersoonsnummer\" : \"123-45-6789\"")
                .contains("\"achternaam\" : \"Smith\"")
                .contains("\"ceremonieSoort\" : \"KLEIN\"");
        assertThat(dossierInzageRepository.findMedewerkers(dossierId, InzageActie.DOSSIER_BEKEKEN))
                .hasSize(inzagesVoor + 1);
    }

    @Test
    void json_bevatAlleGegevensVanDeGetuigen() {
        UUID dossierId = testData.maakConceptDossier();
        dossierAdministrationService.updateGetuigen(dossierId, List.of(
                new ChangeGetuigeDto(1, "Kwik van Willegenburgh", "Kwik Donald", "van Willegenburgh",
                        LocalDate.of(1990, 4, 1), new Postcode("b-1000"), "Brussel", "België",
                        new BurgerServiceNummer("999990007"))));

        tester.executeUrl("beheer/dossiers/" + dossierId + "/json");

        assertThat(tester.getLastResponseAsString())
                .contains("\"volgnummer\" : 1")
                .contains("\"naam\" : \"Kwik van Willegenburgh\"")
                .contains("\"voornamen\" : \"Kwik Donald\"")
                .contains("\"achternaam\" : \"van Willegenburgh\"")
                .contains("\"geboortedatum\" : \"1990-04-01\"")
                // Value type als zijn waarde, niet als {"value": ...}
                .contains("\"postcode\" : \"B-1000\"")
                .contains("\"woonplaats\" : \"Brussel\"")
                .contains("\"land\" : \"België\"")
                .contains("\"bsn\" : \"999990007\"");
    }

    @Test
    void json_onbekendDossier_geeft404() {
        tester.executeUrl("beheer/dossiers/" + UUID.randomUUID() + "/json");

        assertThat(tester.getLastResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void dossiersJson_geeftAlleDossiersMetAanmaakmomentIndieningEnStatusZonderPersoonsgegevens() {
        UUID concept = maakDossierMetPartnerZonderBsn();
        UUID ingediend = testData.maakCompleetDossier();
        marriageIntakeService.dienIn(ingediend);
        int inzagesVoor = dossierInzageRepository.findMedewerkers(concept, InzageActie.DOSSIER_BEKEKEN).size();

        tester.executeUrl("beheer/dossiers/json");

        assertThat(tester.getLastResponse().getStatus()).isEqualTo(200);
        assertThat(tester.getLastResponse().getContentType()).startsWith("application/json");
        List<DossierOverzichtDto> dossiers = JsonMapper.builder().build().readValue(
                tester.getLastResponseAsString(), new TypeReference<List<DossierOverzichtDto>>() {
                });
        assertThat(dossiers).extracting(DossierOverzichtDto::dossierId).contains(concept, ingediend);
        assertThat(dossiers).extracting(DossierOverzichtDto::aangemaaktOp)
                .doesNotContainNull()
                .isSortedAccordingTo(Comparator.reverseOrder());
        assertThat(dossiers).filteredOn(d -> d.dossierId().equals(concept)).singleElement()
                .satisfies(d -> {
                    assertThat(d.status()).isEqualTo(DossierStatus.CONCEPT);
                    assertThat(d.ingediendOp()).isNull();
                });
        assertThat(dossiers).filteredOn(d -> d.dossierId().equals(ingediend)).singleElement()
                .satisfies(d -> {
                    assertThat(d.status()).isEqualTo(DossierStatus.INGEDIEND);
                    assertThat(d.ingediendOp()).isNotNull();
                });
        assertThat(tester.getLastResponseAsString())
                .contains("\"aangemaaktOp\" : \"", "\"ingediendOp\" : null", "\"status\" : \"INGEDIEND\"")
                .doesNotContain("Smith", "999990007");
        assertThat(dossierInzageRepository.findMedewerkers(concept, InzageActie.DOSSIER_BEKEKEN))
                .hasSize(inzagesVoor);
    }

    /** WicketTester slaat de Spring Security filter chain over; dit gaat via een echt HTTP-request. */
    @Test
    void dossiersJson_zonderInloggen_isNietBereikbaar() {
        ExchangeResult response = restTestClient().get().uri("/beheer/dossiers/json").exchange().returnResult();

        assertThat(response.getStatus().is3xxRedirection()).isTrue();
        assertThat(response.getResponseHeaders().getLocation()).hasPath("/login");
    }

    /** WicketTester slaat de Spring Security filter chain over; dit gaat via een echt HTTP-request. */
    @Test
    void json_zonderInloggen_isNietBereikbaar() {
        ExchangeResult response = restTestClient().get().uri("/beheer/dossiers/" + UUID.randomUUID() + "/json")
                .exchange().returnResult();

        assertThat(response.getStatus().is3xxRedirection()).isTrue();
        assertThat(response.getResponseHeaders().getLocation()).hasPath("/login");
    }

    @Test
    void detailPagina_onbekendDossier_gaatTerugNaarOverzicht() {
        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(UUID.randomUUID()));

        tester.assertRenderedPage(DossierAdministrationPage.class);
    }

    @Test
    void detailPagina_bestandToevoegen() throws IOException {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        Path pdf = tempDir.resolve("paspoort.pdf");
        Files.writeString(pdf, "%PDF-1.7 paspoort", StandardCharsets.US_ASCII);

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.BESTANDEN));
        tester.executeAjaxEvent(pad("bijlageToevoegen"), "click");
        RdFormFieldSelect<?> bijlageType =
                (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("bijlageType"));
        assertThat(tester.getLastResponseAsString())
                .contains("d-flex flex-column gap-3", "Type bijlage", "utrecht-select", "Opmerking", "utrecht-textbox",
                        "for=\"" + bijlageType.getInput().getMarkupId() + "\"");
        FormTester form = formTester("bestandToevoegenForm");
        form.select(veld("bestandToevoegenForm", "bijlageType"), 0);
        form.setValue(veld("bestandToevoegenForm", "opmerking"), "Legitimatie van de getuige");
        form.setFile(veld("bestandToevoegenForm", "bestand"), new File(pdf.toFile()), "application/pdf");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("bestandToevoegenForm", "toevoegen"));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastRenderedPage().getPageParameters().get(DossierBeheerBasePage.TAB).toString())
                .isEqualTo("bestanden");
        assertThat(dossierAdministrationService.findDetail(dossierId).bestanden())
                .singleElement()
                .satisfies(b -> {
                    assertThat(b.bestandsnaam()).isEqualTo("paspoort.pdf");
                    assertThat(b.bijlageType()).isEqualTo(DossierBijlageType.GETUIGENLEGITIMATIE);
                    assertThat(b.opmerking()).isEqualTo(new BijlageOpmerking("Legitimatie van de getuige"));
                });
        assertThat(tester.getLastResponseAsString())
                .contains("paspoort.pdf")
                .contains("Getuigenlegitimatie")
                .contains("Legitimatie van de getuige");
    }

    @Test
    void detailPagina_zonderBijlageType_toontValidatie() throws IOException {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        Path pdf = tempDir.resolve("paspoort.pdf");
        Files.writeString(pdf, "%PDF-1.7 paspoort", StandardCharsets.US_ASCII);

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.BESTANDEN));
        tester.executeAjaxEvent(pad("bijlageToevoegen"), "click");
        FormTester form = formTester("bestandToevoegenForm");
        form.setFile(veld("bestandToevoegenForm", "bestand"), new File(pdf.toFile()), "application/pdf");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("bestandToevoegenForm", "toevoegen"));

        tester.assertErrorMessages("Veld 'Type bijlage' is verplicht.");
        assertThat(dossierAdministrationService.findDetail(dossierId).bestanden()).isEmpty();
    }

    @Test
    void detailPagina_teLangeOpmerking_toontValidatie() throws IOException {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        Path pdf = tempDir.resolve("paspoort.pdf");
        Files.writeString(pdf, "%PDF-1.7 paspoort", StandardCharsets.US_ASCII);

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.BESTANDEN));
        tester.executeAjaxEvent(pad("bijlageToevoegen"), "click");
        assertThat(tester.getLastResponseAsString()).contains("maxlength=\"" + BijlageOpmerking.MAX_LENGTE + "\"");
        FormTester form = formTester("bestandToevoegenForm");
        form.select(veld("bestandToevoegenForm", "bijlageType"), 0);
        form.setValue(veld("bestandToevoegenForm", "opmerking"), "a".repeat(BijlageOpmerking.MAX_LENGTE + 1));
        form.setFile(veld("bestandToevoegenForm", "bestand"), new File(pdf.toFile()), "application/pdf");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("bestandToevoegenForm", "toevoegen"));

        tester.assertErrorMessages("De opmerking mag maximaal " + BijlageOpmerking.MAX_LENGTE + " tekens bevatten.");
        assertThat(dossierAdministrationService.findDetail(dossierId).bestanden()).isEmpty();
    }

    @Test
    void detailPagina_nietToegestaanBestand_toontMelding() throws IOException {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        Path exe = tempDir.resolve("programma.exe");
        Files.writeString(exe, "MZ", StandardCharsets.US_ASCII);

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.BESTANDEN));
        tester.executeAjaxEvent(pad("bijlageToevoegen"), "click");
        FormTester form = formTester("bestandToevoegenForm");
        form.select(veld("bestandToevoegenForm", "bijlageType"), 0);
        form.setFile(veld("bestandToevoegenForm", "bestand"), new File(exe.toFile()), "application/octet-stream");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("bestandToevoegenForm", "toevoegen"));

        assertThat(tester.getLastResponseAsString())
                .contains("Dit soort bestand is niet toegestaan")
                .contains("showModal()");
        assertThat(dossierAdministrationService.findDetail(dossierId).bestanden()).isEmpty();
    }

    @Test
    void getuigenPagina_slaatPersoonsgegevensOpEnToontZeOpDeDetailpagina() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(DossierGetuigenUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        assertPaginaSerialiseerbaar();

        FormTester form = formTester("getuigenForm");
        form.setValue(veld("getuigenForm", "voornamen"), "Kwik Donald");
        form.setValue(veld("getuigenForm", "achternaam"), "van Willegenburgh");
        form.setValue(veld("getuigenForm", "geboortedatum"), "1990-04-01");
        form.setValue(veld("getuigenForm", "postcode"), "3011ad");
        form.setValue(veld("getuigenForm", "woonplaats"), "Rotterdam");
        form.setValue(veld("getuigenForm", "bsn"), "999990056");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("getuigenForm", "opslaan"));

        tester.assertNoErrorMessage();
        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString())
                .doesNotContain("jonger dan 18 jaar")
                .contains("Kwik Donald")
                .contains("01-04-1990")
                .contains("3011 AD")
                .contains(">999990056</dd>");
        assertThat(dossierAdministrationService.findDetail(dossierId).getuigen())
                .first()
                .isEqualTo(new DetailGetuigeDto(1, "Kwik van Willegenburgh", "Kwik Donald", "van Willegenburgh",
                        LocalDate.of(1990, 4, 1), new Postcode("3011 AD"), "Rotterdam", "Nederland",
                        new BurgerServiceNummer("999990056")));
    }

    @Test
    void getuigenPagina_buitenlandsAdres_wordtOpgeslagen() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(DossierGetuigenUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        FormTester form = formTester("getuigenForm");
        form.setValue(veld("getuigenForm", "postcode"), "b-1000");
        form.setValue(veld("getuigenForm", "woonplaats"), "Brussel");
        form.setValue(veld("getuigenForm", "land"), "België");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("getuigenForm", "opslaan"));

        tester.assertNoErrorMessage();
        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(dossierAdministrationService.findDetail(dossierId).getuigen())
                .first()
                .extracting(DetailGetuigeDto::postcode, DetailGetuigeDto::land)
                .containsExactly(new Postcode("B-1000"), "België");
    }

    @Test
    void getuigenPagina_naamMetCijfers_slaatNietOp() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(DossierGetuigenUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        FormTester form = formTester("getuigenForm");
        form.setValue(veld("getuigenForm", "naam"), "Kwik 2");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("getuigenForm", "opslaan"));

        tester.assertErrorMessages(
                "Gebruik minstens één letter, en verder alleen spaties, punten, apostroffen of streepjes.");
        assertThat(dossierAdministrationService.findDetail(dossierId).getuigen())
                .first()
                .extracting(DetailGetuigeDto::naam)
                .isEqualTo("Kwik van Willegenburgh");
    }

    @Test
    void getuigenPagina_teKorteNaam_slaatNietOp() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(DossierGetuigenUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        FormTester form = formTester("getuigenForm");
        form.setValue(veld("getuigenForm", "naam"), "K");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("getuigenForm", "opslaan"));

        tester.assertErrorMessages("Naam is korter dan 2 tekens");
    }

    @Test
    void getuigenPagina_inNederlandMetBuitenlandsePostcode_slaatNietOp() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(DossierGetuigenUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        // Het land staat standaard op Nederland
        FormTester form = formTester("getuigenForm");
        form.setValue(veld("getuigenForm", "postcode"), "B-1000");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("getuigenForm", "opslaan"));

        tester.assertRenderedPage(DossierGetuigenUpdatePage.class);
        tester.assertErrorMessages(
                "Getuige 1: geef een Nederlandse postcode op (bijv. 3011 AD) of kies een ander land.");
        assertThat(dossierAdministrationService.findDetail(dossierId).getuigen())
                .extracting(DetailGetuigeDto::postcode)
                .containsOnlyNulls();
    }

    @Test
    void getuigenPagina_ongeldigePostcode_slaatNietOp() {
        UUID dossierId = testData.maakCompleetDossier();
        tester.startPage(DossierGetuigenUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        FormTester form = formTester("getuigenForm");
        form.setValue(veld("getuigenForm", "postcode"), "3011 A?");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("getuigenForm", "opslaan"));

        tester.assertRenderedPage(DossierGetuigenUpdatePage.class);
        assertThat(tester.getLastResponseAsString()).contains("Geef een geldige postcode op");
        assertThat(dossierAdministrationService.findDetail(dossierId).getuigen())
                .extracting(DetailGetuigeDto::postcode)
                .containsOnlyNulls();
    }

    @Test
    void getuigenPagina_getuigeJongerDan18OpCeremonie_slaatOpMetWaarschuwing() {
        UUID dossierId = testData.maakCompleetDossier();
        LocalDate ceremonie = dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk().toLocalDate();
        LocalDate geboortedatum = ceremonie.minusYears(18).plusDays(1);

        slaGeboortedatumEersteGetuigeOp(dossierId, geboortedatum);

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).contains("Getuige 1 is op de dag van de ceremonie ("
                + ceremonie.format(DateTimeFormatter.ofPattern("dd-MM-yyyy")) + ") jonger dan 18 jaar.");
        assertThat(dossierAdministrationService.findDetail(dossierId).getuigen())
                .first()
                .extracting(DetailGetuigeDto::geboortedatum)
                .isEqualTo(geboortedatum);
    }

    @Test
    void getuigenPagina_getuigeOpCeremonie18Jaar_geeftGeenWaarschuwing() {
        UUID dossierId = testData.maakCompleetDossier();
        LocalDate ceremonie = dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk().toLocalDate();

        slaGeboortedatumEersteGetuigeOp(dossierId, ceremonie.minusYears(18));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).doesNotContain("jonger dan 18 jaar");
    }

    private void slaGeboortedatumEersteGetuigeOp(UUID dossierId, LocalDate geboortedatum) {
        tester.startPage(DossierGetuigenUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        FormTester form = formTester("getuigenForm");
        form.setValue(veld("getuigenForm", "geboortedatum"), geboortedatum.toString());
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("getuigenForm", "opslaan"));
    }

    @Test
    void detailPagina_notitiesToevoegenEnNieuwsteEerstWeergeven() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        dossierAdministrationService.createNotitie(dossierId, new CreateDossierNotitieDto("Oudste notitie"));
        dossierAdministrationService.createNotitie(dossierId, new CreateDossierNotitieDto("Bestaande notitie"));

        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.NOTITIES));

        String response = tester.getLastResponseAsString();
        assertThat(response).contains("rd-notitie-tekst");
        assertThat(response).contains("Bestaande notitie", "Oudste notitie");
        assertThat(response).contains("rd-notitie-formulier", "rows=\"8\"");
        assertThat(response).contains("maxlength=\"10000\"", "Maximaal 10.000 tekens.");
        String notities = response.substring(response.indexOf("<h2>Notities</h2>"));
        assertThat(notities).contains("<table class=\"utrecht-table rd-notities-tabel\">", "utrecht-table__header-cell",
                "utrecht-table__body", "utrecht-table__row", "utrecht-table__cell");
        String nieuwsteNotitie = pad("notities") + ":0";
        tester.assertLabel(nieuwsteNotitie + ":auteur", "medewerker");
        tester.assertLabel(nieuwsteNotitie + ":tekst", "Bestaande notitie");
        assertThat(tester.getComponentFromLastRenderedPage(nieuwsteNotitie + ":aangemaakt")
                .getDefaultModelObjectAsString()).isNotBlank();
        assertThat(response.indexOf("Bestaande notitie")).isLessThan(response.indexOf("Oudste notitie"));

        FormTester form = formTester("notitieToevoegenForm");
        form.setValue(veld("notitieToevoegenForm", "notitie"), "Nieuwe notitie");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("notitieToevoegenForm", "toevoegen"));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastRenderedPage().getPageParameters().get(DossierBeheerBasePage.TAB).toString())
                .isEqualTo("notities");
        assertThat(dossierAdministrationService.findNotities(dossierId))
                .extracting(ListDossierNotitieDto::tekst)
                .containsExactly("Nieuwe notitie", "Bestaande notitie", "Oudste notitie");
        assertThat(tester.getLastResponseAsString()).contains("Nieuwe notitie");
    }

    @Test
    void aanmaakPagina_valideertBezoekersaantalBijVerlatenEnBijOpslaan() {
        tester.startPage(DossierCreatePage.class);
        int middelgroot = indexVanSoort(CeremonieSoort.MIDDELGROOT);
        kiesHuwelijkstype("dossierForm", middelgroot);

        verlaatAantalBezoekers("dossierForm", "");
        assertThat(tester.getLastResponseAsString()).contains("verplicht");

        verlaatAantalBezoekers("dossierForm", "3");
        assertThat(tester.getLastResponseAsString()).contains("minimaal 4 en maximaal 16 bezoekers");

        verlaatAantalBezoekers("dossierForm", "4");
        assertThat(tester.getLastResponseAsString()).doesNotContain("minimaal 4 en maximaal 16 bezoekers");

        FormTester form = formTester("dossierForm");
        form.select(veld("dossierForm", "kanaal"), 0);
        form.select(veld("dossierForm", "registratieType"), 0);
        form.select(veld("dossierForm", "huwelijkstype"), middelgroot);
        form.select(veld("dossierForm", "taal"), 0);
        form.setValue(veld("dossierForm", "aantalBezoekers"), "17");
        form.setValue(veld("dossierForm", "bsnPartner1"), "999990007");
        form.setValue(veld("dossierForm", "bsnPartner2"), "999990019");
        form.setValue(veld("dossierForm", "identiteitPartner1Gecontroleerd"), true);
        form.setValue(veld("dossierForm", "identiteitPartner2Gecontroleerd"), true);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("dossierForm", "aanmaken"));
        tester.assertRenderedPage(DossierCreatePage.class);
        assertThat(tester.getLastResponseAsString()).contains("minimaal 4 en maximaal 16 bezoekers");
        assertThat(marriageIntakeService.findDossierIdByBsn(BSN_PARTNER_1)).isEmpty();
    }

    @Test
    void aanmaakPagina_meldtHetzelfdeBsnVoorBeidePartners() {
        tester.startPage(DossierCreatePage.class);
        int middelgroot = indexVanSoort(CeremonieSoort.MIDDELGROOT);
        kiesHuwelijkstype("dossierForm", middelgroot);
        FormTester form = formTester("dossierForm");
        form.select(veld("dossierForm", "kanaal"), 0);
        form.select(veld("dossierForm", "registratieType"), 0);
        form.select(veld("dossierForm", "huwelijkstype"), middelgroot);
        form.select(veld("dossierForm", "taal"), 0);
        form.setValue(veld("dossierForm", "aantalBezoekers"), "10");
        form.setValue(veld("dossierForm", "bsnPartner1"), "999990007");
        form.setValue(veld("dossierForm", "bsnPartner2"), "999990007");
        form.setValue(veld("dossierForm", "identiteitPartner1Gecontroleerd"), true);
        form.setValue(veld("dossierForm", "identiteitPartner2Gecontroleerd"), true);
        tester.addRequestHeader("sec-fetch-site", "same-origin");

        form.submit(veld("dossierForm", "aanmaken"));

        tester.assertRenderedPage(DossierCreatePage.class);
        assertThat(tester.getMessages(FeedbackMessage.ERROR))
                .extracting(Object::toString)
                .containsExactly("Partner 1 en partner 2 hebben hetzelfde BSN.");
        assertThat(marriageIntakeService.findDossierIdByBsn(BSN_PARTNER_1)).isEmpty();
    }

    @Test
    void aanmaakPagina_valideertBsnBijVerlaten() {
        tester.startPage(DossierCreatePage.class);
        FormTester form = formTester("dossierForm");
        form.setValue(veld("dossierForm", "bsnPartner1"), "ongeldig");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        RdFormFieldTextInput<?> bsn = (RdFormFieldTextInput<?>) tester.getComponentFromLastRenderedPage(pad("bsnPartner1"));
        tester.executeAjaxEvent(bsn.getTextField(), "blur");
        assertThat(tester.getMessages(FeedbackMessage.ERROR)).isNotEmpty();
    }

    @Test
    void ceremonieWijzigen_valideertBezoekersaantalBijVerlaten() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        tester.startPage(DossierCeremonieUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        kiesHuwelijkstype("ceremonieForm", indexVanSoort(CeremonieSoort.MIDDELGROOT));

        verlaatAantalBezoekers("ceremonieForm", "3");

        assertThat(tester.getLastResponseAsString()).contains("minimaal 4 en maximaal 16 bezoekers");
        assertThat(dossierAdministrationService.findDetail(dossierId).aantalBezoekers()).isEqualTo(4);
    }

    private int indexVanSoort(CeremonieSoort soort) {
        List<ListMarriageTypeDto> typen = marriageTypeAdministrationService.findAll();
        return typen.indexOf(typen.stream().filter(t -> t.soort() == soort).findFirst().orElseThrow());
    }

    private void kiesHuwelijkstype(String formulier, int index) {
        formTester(formulier).select(veld(formulier, "huwelijkstype"), index);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        RdFormFieldSelect<?> type = (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("huwelijkstype"));
        tester.executeAjaxEvent(type.getInput(), "change");
    }

    private void verlaatAantalBezoekers(String formulier, String waarde) {
        formTester(formulier).setValue(veld(formulier, "aantalBezoekers"), waarde);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.executeAjaxEvent(aantalBezoekers(), "blur");
    }

    private Component aantalBezoekers() {
        return ((RdFormFieldTextInput<?>) tester.getComponentFromLastRenderedPage(pad("aantalBezoekers")))
                .getTextField();
    }

    @Test
    void aanmaakPagina_maaktDossierAanVoorPartnerZonderBsn() {
        ListMarriageTypeDto type = marriageTypeAdministrationService.findAll().getFirst();
        ChangeMarriageTypeDto typeDetails = marriageTypeAdministrationService.findById(type.id()).orElseThrow();
        marriageTypeAdministrationService.update(new ChangeMarriageTypeDto(typeDetails.id(), typeDetails.soort(),
                typeDetails.titel(), typeDetails.tekst(), typeDetails.prijs(), typeDetails.url(),
                typeDetails.locatieId(), false));

        tester.startPage(DossierCreatePage.class);

        assertThat(tester.getLastResponseAsString())
                .contains(type.titel())
                .contains("Gratis", "Eenvoudig", "Standaard")
                .doesNotContain("Middelgroot");

        // Partner 2 heeft geen BSN: de velden voor de persoonsgegevens verschijnen
        FormTester toggle = formTester("dossierForm");
        toggle.setValue(veld("dossierForm", "partner2ZonderBsn"), true);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.executeAjaxEvent(tester.getComponentFromLastRenderedPage(
                pad("dossierForm") + ":" + veld("dossierForm", "partner2ZonderBsn")), "change");

        FormTester form = formTester("dossierForm");
        form.select(veld("dossierForm", "kanaal"), 1);
        form.select(veld("dossierForm", "registratieType"), 0);
        form.select(veld("dossierForm", "huwelijkstype"), 0);
        form.select(veld("dossierForm", "taal"), 0);
        form.setValue(veld("dossierForm", "bsnPartner1"), "999990007");
        form.setValue(veld("dossierForm", "identiteitPartner1Gecontroleerd"), true);
        form.setValue(veld("dossierForm", "persoonsnummer"), "123-45-6789");
        form.setValue(veld("dossierForm", "achternaam"), "Smith");
        form.setValue(veld("dossierForm", "voornamen"), "John");
        form.setValue(veld("dossierForm", "geboortedatum"), "1990-04-01");
        form.setValue(veld("dossierForm", "nationaliteit"), "Amerikaanse");
        form.setValue(veld("dossierForm", "identiteitPartner2Gecontroleerd"), true);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("dossierForm", "aanmaken"));

        tester.assertNoErrorMessage();
        tester.assertRenderedPage(DossierDetailPage.class);
        UUID dossierId = marriageIntakeService.findDossierIdByBsn(BSN_PARTNER_1).orElseThrow();
        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.kanaal()).isEqualTo(AanmaakKanaal.VIDEO);
        assertThat(detail.huwelijkstypeId()).isEqualTo(type.id());
        assertThat(detail.ceremonieSoort()).isEqualTo(type.soort());
        assertThat(detail.taal()).isEqualTo(CeremonieTaal.NEDERLANDS);
        assertThat(detail.aantalBezoekers()).isEqualTo(4);
        assertThat(detail.partners()).hasSize(2);
        assertThat(detail.partners().get(1).gegevens().buitenlandsPersoonsnummer())
                .isEqualTo(new BuitenlandsPersoonsnummer("123-45-6789"));
    }

    @Test
    void partnerToevoegen_zonderBsnEnZonderControle_enDaarnaIdentiteitVastleggen() {
        UUID dossierId = testData.maakConceptDossier();
        tester.startPage(DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.PARTNERS));
        tester.clickLink(pad("partnerToevoegen"));
        tester.assertRenderedPage(DossierPartnerCreatePage.class);

        formTester("partnerForm").setValue(veld("partnerForm", "zonderBsn"), true);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.executeAjaxEvent(tester.getComponentFromLastRenderedPage(
                pad("partnerForm") + ":" + veld("partnerForm", "zonderBsn")), "change");

        FormTester form = formTester("partnerForm");
        form.setValue(veld("partnerForm", "persoonsnummer"), "123-45-6789");
        form.setValue(veld("partnerForm", "achternaam"), "Smith");
        form.setValue(veld("partnerForm", "voornamen"), "John");
        form.setValue(veld("partnerForm", "geboortedatum"), "1990-04-01");
        form.setValue(veld("partnerForm", "emailadres"), "john@example.com");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("partnerForm", "toevoegen"));

        tester.assertNoErrorMessage();
        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString())
                .contains("Smith", "john@example.com", "Nog niet gecontroleerd",
                        "De identiteit van een partner is nog niet gecontroleerd.")
                .doesNotContain("Partner 2 toevoegen");

        tester.startPage(DossierPartnerUpdatePage.class, DossierPartnerUpdatePage.parametersVoor(dossierId, 2));
        FormTester wijzigen = formTester("partnerForm");
        wijzigen.setValue(veld("partnerForm", "identiteitGecontroleerd"), true);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        wijzigen.submit(veld("partnerForm", "opslaan"));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString())
                .contains("Gecontroleerd door medewerker")
                .doesNotContain("Nog niet gecontroleerd");
    }

    @Test
    void partnerToevoegen_metHetBsnVanPartner1_toontMelding() {
        UUID dossierId = testData.maakConceptDossier();
        tester.startPage(DossierPartnerCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        assertPaginaSerialiseerbaar();

        FormTester form = formTester("partnerForm");
        form.setValue(veld("partnerForm", "bsn"), CompleetDossierTestData.BSN_PARTNER_1.getValue());
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("partnerForm", "toevoegen"));

        tester.assertRenderedPage(DossierPartnerCreatePage.class);
        assertThat(tester.getLastResponseAsString()).contains("Partner 1 en partner 2 hebben hetzelfde BSN.");
    }

    @Test
    void partnerToevoegen_bijTweePartners_gaatTerugNaarHetDossier() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();

        tester.startPage(DossierPartnerCreatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        tester.assertRenderedPage(DossierDetailPage.class);
    }

    @Test
    void beheerpagina_isNederlandsOokAlsDeSessieEenAndereTaalHeeft() {
        tester.getSession().setLocale(Locale.ENGLISH);
        tester.startPage(DossierCreatePage.class);

        FormTester form = formTester("dossierForm");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("dossierForm", "aanmaken"));

        assertThat(tester.getMessages(FeedbackMessage.ERROR))
                .extracting(String::valueOf)
                .isNotEmpty()
                .allSatisfy(m -> assertThat(m).doesNotContain("required"))
                .anySatisfy(m -> assertThat(m).contains("verplicht"));
    }

    @Test
    void aanmaakPagina_maaktDossierMetVrijeLocatie() {
        tester.startPage(DossierCreatePage.class);
        assertThat(tester.getLastResponseAsString()).doesNotContain("Vrije locatie</label>");
        FormTester form = formTester("dossierForm");
        form.select(veld("dossierForm", "huwelijkstype"), grootHuwelijkstypeIndex());
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        RdFormFieldSelect<?> ceremonie = (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("huwelijkstype"));
        tester.executeAjaxEvent(ceremonie.getInput(), "change");

        ListLocatieDto vrijeLocatie = locationAdministrationService.findAllLocaties().stream()
                .filter(ListLocatieDto::vrijeLocatie)
                .findFirst().orElseThrow();
        int vrijeLocatieIndex = locationAdministrationService.findAllLocaties().indexOf(vrijeLocatie);
        form = formTester("dossierForm");
        form.select(veld("dossierForm", "locatie"), vrijeLocatieIndex);
        RdFormFieldSelect<?> locatie = (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("locatie"));
        tester.executeAjaxEvent(locatie.getInput(), "change");
        assertThat(tester.getLastResponseAsString()).contains("Naam van de locatie");

        form = formTester("dossierForm");
        form.select(veld("dossierForm", "kanaal"), 0);
        form.select(veld("dossierForm", "registratieType"), 0);
        form.select(veld("dossierForm", "huwelijkstype"), grootHuwelijkstypeIndex());
        form.select(veld("dossierForm", "taal"), 0);
        form.setValue(veld("dossierForm", "aantalBezoekers"), "6");
        form.select(veld("dossierForm", "locatie"), vrijeLocatieIndex);
        form.setValue(veld("dossierForm", "bsnPartner1"), "999990007");
        form.setValue(veld("dossierForm", "bsnPartner2"), "999990019");
        form.setValue(veld("dossierForm", "identiteitPartner1Gecontroleerd"), true);
        form.setValue(veld("dossierForm", "identiteitPartner2Gecontroleerd"), true);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("dossierForm", "aanmaken"));

        tester.assertRenderedPage(DossierCreatePage.class);
        assertThat(tester.getMessages(FeedbackMessage.ERROR))
                .extracting(String::valueOf)
                .anySatisfy(m -> assertThat(m).contains("Naam van de locatie", "verplicht"))
                .anySatisfy(m -> assertThat(m).contains("Adres van de locatie", "verplicht"))
                .anySatisfy(m -> assertThat(m).contains("Telefoonnummer van de locatie", "verplicht"));
        assertThat(marriageIntakeService.findDossierIdByBsn(BSN_PARTNER_1)).isEmpty();

        form = formTester("dossierForm");
        form.select(veld("dossierForm", "kanaal"), 0);
        form.select(veld("dossierForm", "registratieType"), 0);
        form.select(veld("dossierForm", "huwelijkstype"), grootHuwelijkstypeIndex());
        form.select(veld("dossierForm", "taal"), 0);
        form.setValue(veld("dossierForm", "aantalBezoekers"), "6");
        form.select(veld("dossierForm", "locatie"), vrijeLocatieIndex);
        form.setValue(veld("dossierForm", "bsnPartner1"), "999990007");
        form.setValue(veld("dossierForm", "bsnPartner2"), "999990019");
        form.setValue(veld("dossierForm", "identiteitPartner1Gecontroleerd"), true);
        form.setValue(veld("dossierForm", "identiteitPartner2Gecontroleerd"), true);
        form.setValue(veld("dossierForm", "vrijeLocatieNaam"), "Tuinzaal");
        form.setValue(veld("dossierForm", "vrijeLocatieAdres"), "Straat 1, Rotterdam");
        form.setValue(veld("dossierForm", "vrijeLocatieTelefoonnummer"), "0101234567");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("dossierForm", "aanmaken"));

        tester.assertNoErrorMessage();
        tester.assertRenderedPage(DossierDetailPage.class);
        UUID dossierId = marriageIntakeService.findDossierIdByBsn(BSN_PARTNER_1).orElseThrow();
        assertThat(dossierAdministrationService.findDetail(dossierId).vrijeTrouwlocatie().naam())
                .isEqualTo("Tuinzaal");
    }

    @Test
    void aanmaakPagina_ongeldigTelefoonnummerVrijeLocatie_toontFoutBijVerlatenVanHetVeld() {
        tester.startPage(DossierCreatePage.class);
        FormTester form = formTester("dossierForm");
        form.select(veld("dossierForm", "huwelijkstype"), grootHuwelijkstypeIndex());
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        RdFormFieldSelect<?> huwelijkstype = (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("huwelijkstype"));
        tester.executeAjaxEvent(huwelijkstype.getInput(), "change");

        List<ListLocatieDto> locaties = locationAdministrationService.findAllLocaties();
        int vrijeLocatieIndex = locaties.indexOf(locaties.stream()
                .filter(ListLocatieDto::vrijeLocatie)
                .findFirst().orElseThrow());
        form = formTester("dossierForm");
        form.select(veld("dossierForm", "locatie"), vrijeLocatieIndex);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        RdFormFieldSelect<?> locatie = (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("locatie"));
        tester.executeAjaxEvent(locatie.getInput(), "change");

        form = formTester("dossierForm");
        form.setValue(veld("dossierForm", "vrijeLocatieTelefoonnummer"), "geen nummer");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.executeAjaxEvent(telefoonnummerVrijeLocatie(), "blur");
        assertThat(tester.getLastResponseAsString()).contains("Geef een geldig telefoonnummer op");

        form = formTester("dossierForm");
        form.setValue(veld("dossierForm", "vrijeLocatieTelefoonnummer"), "0101234567");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.executeAjaxEvent(telefoonnummerVrijeLocatie(), "blur");
        assertThat(tester.getLastResponseAsString()).doesNotContain("Geef een geldig telefoonnummer op");
    }

    @Test
    void ceremonieWijzigenPaginaKanAlleCeremoniegegevensAanpassen() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        tester.startPage(DossierCeremonieUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        FormTester form = formTester("ceremonieForm");
        form.select(veld("ceremonieForm", "huwelijkstype"), grootHuwelijkstypeIndex());
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        RdFormFieldSelect<?> huwelijkstype =
                (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("huwelijkstype"));
        tester.executeAjaxEvent(huwelijkstype.getInput(), "change");

        ListLocatieDto vrijeLocatie = locationAdministrationService.findAllLocaties().stream()
                .filter(ListLocatieDto::vrijeLocatie)
                .findFirst().orElseThrow();
        int vrijeLocatieIndex = locationAdministrationService.findAllLocaties().indexOf(vrijeLocatie);
        form = formTester("ceremonieForm");
        form.select(veld("ceremonieForm", "registratieType"), 0);
        form.select(veld("ceremonieForm", "huwelijkstype"), grootHuwelijkstypeIndex());
        form.select(veld("ceremonieForm", "taal"), 1);
        form.setValue(veld("ceremonieForm", "aantalBezoekers"), "8");
        form.select(veld("ceremonieForm", "locatie"), vrijeLocatieIndex);
        RdFormFieldSelect<?> locatie =
                (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("locatie"));
        tester.executeAjaxEvent(locatie.getInput(), "change");

        form = formTester("ceremonieForm");
        form.select(veld("ceremonieForm", "registratieType"), 0);
        form.select(veld("ceremonieForm", "huwelijkstype"), grootHuwelijkstypeIndex());
        form.select(veld("ceremonieForm", "taal"), 1);
        form.setValue(veld("ceremonieForm", "aantalBezoekers"), "8");
        form.select(veld("ceremonieForm", "locatie"), vrijeLocatieIndex);
        form.setValue(veld("ceremonieForm", "vrijeLocatieNaam"), "Serre");
        form.setValue(veld("ceremonieForm", "vrijeLocatieAdres"), "Straat 2, Rotterdam");
        form.setValue(veld("ceremonieForm", "vrijeLocatieTelefoonnummer"), "0107654321");
        form.setValue(veld("ceremonieForm", "vrijeLocatieContactpersoon"), "Contactpersoon");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("ceremonieForm", "opslaan"));

        tester.assertNoErrorMessage();
        tester.assertRenderedPage(DossierDetailPage.class);
        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.registratieType()).isEqualTo(RegistratieType.HUWELIJK);
        assertThat(detail.ceremonieSoort()).isEqualTo(CeremonieSoort.GROOT);
        assertThat(detail.taal()).isEqualTo(CeremonieTaal.ENGELS);
        assertThat(detail.aantalBezoekers()).isEqualTo(8);
        assertThat(detail.vrijeTrouwlocatie().naam()).isEqualTo("Serre");
        assertThat(detail.vrijeTrouwlocatie().adres()).isEqualTo("Straat 2, Rotterdam");
        assertThat(detail.vrijeTrouwlocatie().telefoonnummer()).isEqualTo(new Telefoonnummer("0107654321"));
        assertThat(detail.vrijeTrouwlocatie().contactpersoon()).isEqualTo("Contactpersoon");
    }

    @Test
    void ceremonieWijzigenVerbergtBezoekersveldVoorKleinEnToontTekstVoorAndereSoorten() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        tester.startPage(DossierCeremonieUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));

        assertThat(Jsoup.parse(tester.getLastResponseAsString()).select("input[type=number]"))
                .isEmpty();
        tester.assertContainsNot("Aantal bezoekers");
        tester.assertContains("Alleen u, uw partner en uw 2 getuigen kunnen naar de ceremonie komen.");

        FormTester form = formTester("ceremonieForm");
        form.select(veld("ceremonieForm", "taal"), CeremonieTaal.values().length - 1);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        RdFormFieldSelect<?> taal = (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("taal"));
        tester.executeAjaxEvent(taal.getInput(), "change");
        tester.assertContains("Alleen u, uw partner, uw 2 getuigen en de tolk kunnen naar de ceremonie komen.");

        form = formTester("ceremonieForm");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("ceremonieForm", "opslaan"));
        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(dossierAdministrationService.findDetail(dossierId).aantalBezoekers()).isEqualTo(5);

        tester.startPage(DossierCeremonieUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        ListMarriageTypeDto middelgroot = marriageTypeAdministrationService.findAll().stream()
                .filter(type -> type.soort() == CeremonieSoort.MIDDELGROOT)
                .findFirst().orElseThrow();
        int index = marriageTypeAdministrationService.findAll().indexOf(middelgroot);
        form = formTester("ceremonieForm");
        form.select(veld("ceremonieForm", "huwelijkstype"), index);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        RdFormFieldSelect<?> huwelijkstype =
                (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("huwelijkstype"));
        tester.executeAjaxEvent(huwelijkstype.getInput(), "change");

        tester.assertVisible(pad("aantalBezoekers"));
        tester.assertContains("minimaal 4 en maximaal 16. U, uw partner, de getuigen en eventueel de tolk tellen mee.");
    }

    @Test
    void aanmaakPagina_zonderIdentiteitscontrole_maaktGeenDossierAan() {
        tester.startPage(DossierCreatePage.class);

        FormTester form = formTester("dossierForm");
        form.select(veld("dossierForm", "kanaal"), 0);
        form.select(veld("dossierForm", "registratieType"), 0);
        form.select(veld("dossierForm", "huwelijkstype"), 0);
        form.select(veld("dossierForm", "taal"), 0);
        form.setValue(veld("dossierForm", "aantalBezoekers"), "6");
        form.setValue(veld("dossierForm", "bsnPartner1"), "999990007");
        form.setValue(veld("dossierForm", "bsnPartner2"), "999990019");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("dossierForm", "aanmaken"));

        tester.assertRenderedPage(DossierCreatePage.class);
        assertThat(tester.getLastResponseAsString()).contains("Controleer de identiteit van beide partners");
        assertThat(marriageIntakeService.findDossierIdByBsn(BSN_PARTNER_1)).isEmpty();
    }

    @Test
    void aanmaakPagina_toontHuwelijkstypenOpPrijsGoedkoopsteBovenaan() {
        tester.startPage(DossierCreatePage.class);

        RdFormFieldSelect<?> huwelijkstype =
                (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("huwelijkstype"));
        List<Bedrag> prijzen = huwelijkstype.getInput().getChoices().stream()
                .map(t -> ((ListMarriageTypeDto) t).prijs())
                .toList();
        assertThat(prijzen).hasSizeGreaterThan(1).isSorted();
    }

    @Test
    void aanmaakPagina_meldtTeWeinigBezoekersVoorHetHuwelijkstype() {
        ListMarriageTypeDto middelgroot = marriageTypeAdministrationService.findAll().stream()
                .filter(t -> t.soort() == CeremonieSoort.MIDDELGROOT).findFirst().orElseThrow();
        int index = marriageTypeAdministrationService.findAll().indexOf(middelgroot);
        tester.startPage(DossierCreatePage.class);

        FormTester form = formTester("dossierForm");
        form.select(veld("dossierForm", "kanaal"), 0);
        form.select(veld("dossierForm", "registratieType"), 0);
        form.select(veld("dossierForm", "huwelijkstype"), index);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        RdFormFieldSelect<?> huwelijkstype =
                (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("huwelijkstype"));
        tester.executeAjaxEvent(huwelijkstype.getInput(), "change");
        form = formTester("dossierForm");
        form.select(veld("dossierForm", "taal"), 0);
        form.setValue(veld("dossierForm", "aantalBezoekers"), "3");
        form.setValue(veld("dossierForm", "bsnPartner1"), "999990007");
        form.setValue(veld("dossierForm", "identiteitPartner1Gecontroleerd"), true);
        form.setValue(veld("dossierForm", "bsnPartner2"), "999990019");
        form.setValue(veld("dossierForm", "identiteitPartner2Gecontroleerd"), true);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("dossierForm", "aanmaken"));

        tester.assertRenderedPage(DossierCreatePage.class);
        tester.assertErrorMessages("Bij een middelgroot huwelijk komen minimaal 4 en maximaal 16 bezoekers.");
        assertThat(marriageIntakeService.findDossierIdByBsn(BSN_PARTNER_1)).isEmpty();
    }

    @Test
    void ceremonieWijzigen_bewaartHetGeselecteerdeHuwelijkstype() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        ListMarriageTypeDto type = marriageTypeAdministrationService.findAll().stream()
                .filter(t -> t.soort() == CeremonieSoort.MIDDELGROOT).findFirst().orElseThrow();
        int index = marriageTypeAdministrationService.findAll().indexOf(type);

        tester.startPage(DossierCeremonieUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        assertThat(tester.getLastResponseAsString()).contains(type.titel());
        FormTester form = formTester("ceremonieForm");
        form.select(veld("ceremonieForm", "registratieType"), 0);
        form.select(veld("ceremonieForm", "huwelijkstype"), index);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        RdFormFieldSelect<?> huwelijkstype =
                (RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(pad("huwelijkstype"));
        tester.executeAjaxEvent(huwelijkstype.getInput(), "change");
        form = formTester("ceremonieForm");
        form.select(veld("ceremonieForm", "taal"), 0);
        form.setValue(veld("ceremonieForm", "aantalBezoekers"), "6");
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("ceremonieForm", "opslaan"));

        tester.assertNoErrorMessage();
        tester.assertRenderedPage(DossierDetailPage.class);
        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.huwelijkstypeId()).isEqualTo(type.id());
        assertThat(detail.ceremonieSoort()).isEqualTo(type.soort());
    }

    @Test
    void gebruiktHuwelijkstypeWijzigenToontEenMelding() {
        maakDossierMetPartnerZonderBsn();
        long typeId = huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN);
        tester.startPage(MarriageTypeUpdatePage.class, new PageParameters().add("id", typeId));
        FormTester form = formTester("huwelijkstypeForm");
        form.select(veld("huwelijkstypeForm", "soort"), 1);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("huwelijkstypeForm", "opslaan"));

        tester.assertRenderedPage(MarriageTypeUpdatePage.class);
        assertThat(tester.getLastResponseAsString()).contains("Dit huwelijkstype is gekoppeld aan een dossier.");
    }

    private UUID maakDossierMetPartnerZonderBsn() {
        return dossierAdministrationService.create(new CreateBalieDossierDto(AanmaakKanaal.BALIE,
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), BSN_PARTNER_1, null,
                new BuitenlandsPersoonsnummer("123-45-6789"),
                new PersoonsgegevensDto("Smith", "John", LocalDate.of(1990, 4, 1), "Boston", "Amerikaanse", "Ongehuwd"),
                null, null, CeremonieTaal.NEDERLANDS, 4));
    }

    /** De positie van een huwelijkstype met een grote ceremonie in de keuzelijst: alleen daarbij kies je een locatie. */
    private Component telefoonnummerVrijeLocatie() {
        return ((RdFormFieldTextInput<?>) tester.getComponentFromLastRenderedPage(pad("vrijeLocatieTelefoonnummer")))
                .getTextField();
    }

    private int grootHuwelijkstypeIndex() {
        List<ListMarriageTypeDto> typen = marriageTypeAdministrationService.findAll();
        return typen.indexOf(typen.stream().filter(t -> t.soort() == CeremonieSoort.GROOT).findFirst().orElseThrow());
    }

    /**
     * In productie bewaart Wicket de pagina geserialiseerd in de pagestore. Een method reference naar een geërfde
     * methode zoals {@code RegistratieType::name} en {@code CeremonieTaal::name} (beide {@code Enum.name()}) wordt
     * na deserialisatie door Java niet meer onderscheiden: de keuzelijst voor taal kreeg de renderer van
     * registratietype en opslaan gaf een ClassCastException.
     */
    @Test
    void aanmaakPagina_keuzelijstenWerkenNaSerialisatieVanDePagina() {
        tester.startPage(DossierCreatePage.class);

        org.apache.wicket.serialize.ISerializer serializer = application.getFrameworkSettings().getSerializer();
        org.apache.wicket.Page pagina = (org.apache.wicket.Page) serializer.deserialize(
                serializer.serialize(tester.getLastRenderedPage()));

        assertThat(keuzeId(pagina, "registratieType", RegistratieType.HUWELIJK)).isEqualTo("HUWELIJK");
        assertThat(keuzeId(pagina, "taal", CeremonieTaal.ENGELS)).isEqualTo("ENGELS");
    }

    @SuppressWarnings("unchecked")
    private static <T> String keuzeId(org.apache.wicket.Page pagina, String id, T keuze) {
        RdFormFieldSelect<T> veld = pagina.visitChildren(RdFormFieldSelect.class,
                (RdFormFieldSelect<T> c, org.apache.wicket.util.visit.IVisit<RdFormFieldSelect<T>> visit) -> {
                    if (c.getId().equals(id)) {
                        visit.stop(c);
                    }
                });
        return veld.getInput().getChoiceRenderer().getIdValue(keuze, 0);
    }
}
