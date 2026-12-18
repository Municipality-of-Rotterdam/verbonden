package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;

@Transactional
class DatumKiezenPageTest extends BaseWicketTest {

    private static final String VERDER_CONTAINER = "pageLayout:pageLayout_body:pageBody:pageBody_body:verderContainer";

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @BeforeEach
    void setUpData() {
        for (ListLocatieDto locatie : locationAdministrationService.findAllLocaties()) {
            locationAdministrationService.findBeschikbaarheden(locatie.id())
                    .forEach(b -> locationAdministrationService.deleteBeschikbaarheid(b.id()));
            locationAdministrationService.findNietBeschikbareDagen(locatie.id())
                    .forEach(d -> locationAdministrationService.deleteNietBeschikbareDag(d.id()));
        }
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void paginaRendertMetDatePicker() {
        long locatieId = vindGekoppeldeLocatieId(CeremonieSoort.KLEIN);

        maakBeschikbaarheid(locatieId, CeremonieSoort.KLEIN, DayOfWeek.MONDAY,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 10);

        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);

        PageParameters params = new PageParameters();
        params.add("dossierId", dossierId.toString());
        tester.startPage(DatumKiezenPage.class, params);

        tester.assertRenderedPage(DatumKiezenPage.class);

        String response = tester.getLastResponseAsString();
        assertThat(response).contains("rods-date-picker");
        assertThat(response).contains("utrecht-button");
        assertThat(response)
                .contains("Datum en tijd")
                .contains("Kies een datum voor uw ceremonie.")
                .contains("U kunt alleen een beschikbare dag kiezen. Dagen die niet beschikbaar zijn, zijn grijs.")
                .contains("Kies hoe laat uw ceremonie begint.")
                .contains("Uw ceremonie is op:")
                .contains("Bevestig deze datum en tijd");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void datePickerBeschikbareSlots() {
        long locatieId = vindGekoppeldeLocatieId(CeremonieSoort.KLEIN);

        maakBeschikbaarheid(locatieId, CeremonieSoort.KLEIN, DayOfWeek.MONDAY,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 10);

        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);

        PageParameters params = new PageParameters();
        params.add("dossierId", dossierId.toString());
        tester.startPage(DatumKiezenPage.class, params);

        tester.assertRenderedPage(DatumKiezenPage.class);

        String response = tester.getLastResponseAsString();
        assertThat(response).contains("el.options");
    }

    @Test
    @WithMockUser(username = "999990019", roles = "BURGER")
    void datePickerGeenBeschikbareSlotsZonderBeschikbaarheid() {
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);

        PageParameters params = new PageParameters();
        params.add("dossierId", dossierId.toString());
        tester.startPage(DatumKiezenPage.class, params);

        tester.assertRenderedPage(DatumKiezenPage.class);

        String response = tester.getLastResponseAsString();
        assertThat(response).contains("rods-date-picker");
        assertThat(response).doesNotContain("el.options");
    }

    /** Geen breadcrumb meer en dus ook geen link naar Mijn Loket; alleen de Terug-link blijft. */
    @Test
    @WithMockUser(username = "999990019", roles = "BURGER")
    void toontGeenBreadcrumb() {
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);

        tester.startPage(DatumKiezenPage.class, dossierParams(dossierId));

        String response = tester.getLastResponseAsString();
        assertThat(response).doesNotContain("utrecht-breadcrumb-nav");
        assertThat(response).doesNotContain("Mijn Loket");
        assertThat(response).contains("href=\"../de-dag\"");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void eenvoudigDossierToontBeschikbareSlots() {
        long locatieId = vindGekoppeldeLocatieId(CeremonieSoort.MIDDELGROOT);

        maakBeschikbaarheid(locatieId, CeremonieSoort.MIDDELGROOT, DayOfWeek.WEDNESDAY,
                LocalTime.of(10, 0), LocalTime.of(11, 0), 15);

        UUID dossierId = maakDossier(CeremonieSoort.MIDDELGROOT);

        PageParameters params = new PageParameters();
        params.add("dossierId", dossierId.toString());
        tester.startPage(DatumKiezenPage.class, params);

        tester.assertRenderedPage(DatumKiezenPage.class);

        String response = tester.getLastResponseAsString();
        assertThat(response).contains("el.options");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void volledigeDossierFlow_vanIntakeNaarDatumKiezen() {
        long locatieId = vindGekoppeldeLocatieId(CeremonieSoort.KLEIN);

        maakBeschikbaarheid(locatieId, CeremonieSoort.KLEIN, DayOfWeek.MONDAY,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 10);

        tester.startPage(MarriageIntakePage.class);
        tester.assertRenderedPage(MarriageIntakePage.class);

        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);

        PageParameters deDagParams = new PageParameters();
        deDagParams.add("dossierId", dossierId.toString());
        tester.startPage(DeDagPage.class, deDagParams);
        tester.assertRenderedPage(DeDagPage.class);

        PageParameters datumParams = new PageParameters();
        datumParams.add("dossierId", dossierId.toString());
        tester.startPage(DatumKiezenPage.class, datumParams);
        tester.assertRenderedPage(DatumKiezenPage.class);

        String response = tester.getLastResponseAsString();
        assertThat(response).contains("rods-date-picker");
        assertThat(response).contains("el.options");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void kalenderOpentOpMaandVanEersteBeschikbareTijdslot() {
        long locatieId = vindGekoppeldeLocatieId(CeremonieSoort.KLEIN);
        LocalDate vanaf = LocalDate.now().plusMonths(3).withDayOfMonth(1);
        maakBeschikbaarheid(locatieId, CeremonieSoort.KLEIN, DayOfWeek.MONDAY,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 10, vanaf);
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);
        LocalDate eersteDag = marriageIntakeService.findAllBeschikbareSlots(dossierId).stream()
                .min(LocalDateTime::compareTo).orElseThrow().toLocalDate();

        tester.startPage(DatumKiezenPage.class, dossierParams(dossierId));

        assertThat(eersteDag).isAfterOrEqualTo(vanaf);
        assertThat(tester.getLastResponseAsString()).contains("visible-date=\"" + eersteDag + "\"");
    }

    /**
     * Zonder gekozen tijd toonde de kalender onder de tijden "woensdag 20 januari 2027 om 01:00": de tijd van
     * {@code visible-date} (middernacht UTC). Het script verbergt die samenvatting tot er een tijd is gekozen.
     * WicketTester voert geen JavaScript uit; deze test bewaakt dat het script op de pagina staat.
     */
    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void kalenderToontDeSamenvattingPasAlsEenTijdIsGekozen() {
        long locatieId = vindGekoppeldeLocatieId(CeremonieSoort.KLEIN);
        maakBeschikbaarheid(locatieId, CeremonieSoort.KLEIN, DayOfWeek.MONDAY,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 10);
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);

        tester.startPage(DatumKiezenPage.class, dossierParams(dossierId));

        assertThat(tester.getLastResponseAsString())
                .contains(":host(:not([data-tijd-gekozen])) .rods-date-panels__footer > p:first-child")
                .contains("datePicker.toggleAttribute(\"data-tijd-gekozen\", datePicker.value !== \"\")");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void kalenderMetGeboektTijdslot_krijgtGeenVisibleDate() {
        long locatieId = vindGekoppeldeLocatieId(CeremonieSoort.KLEIN);
        maakBeschikbaarheid(locatieId, CeremonieSoort.KLEIN, DayOfWeek.MONDAY,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 10);
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);
        LocalDateTime geboekt = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();
        marriageIntakeService.slaAfspraakOp(dossierId, geboekt.toLocalDate(), geboekt.toLocalTime());

        tester.startPage(DatumKiezenPage.class, dossierParams(dossierId));

        // De kalender opent dan al op de maand van de gekozen datum (via value).
        assertThat(tester.getLastResponseAsString()).doesNotContain("visible-date");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void geboektTijdslotIsGeselecteerdEnKiesbaar() {
        long locatieId = vindGekoppeldeLocatieId(CeremonieSoort.KLEIN);
        maakBeschikbaarheid(locatieId, CeremonieSoort.KLEIN, DayOfWeek.MONDAY,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 10);
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);
        LocalDateTime geboekt = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();
        marriageIntakeService.slaAfspraakOp(dossierId, geboekt.toLocalDate(), geboekt.toLocalTime());

        tester.startPage(DatumKiezenPage.class, dossierParams(dossierId));

        tester.assertRenderedPage(DatumKiezenPage.class);
        String geboektAlsTekst = geboekt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));
        assertThat(tester.getLastResponseAsString())
                .contains("value=\"" + geboektAlsTekst + "\"")
                .contains("{ \"value\": \"" + geboektAlsTekst + "\" }");
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void geboektTijdslotOpnieuwBevestigen_behoudtAfspraak() {
        long locatieId = vindGekoppeldeLocatieId(CeremonieSoort.KLEIN);
        maakBeschikbaarheid(locatieId, CeremonieSoort.KLEIN, DayOfWeek.MONDAY,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 10);
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);
        LocalDateTime geboekt = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();
        marriageIntakeService.slaAfspraakOp(dossierId, geboekt.toLocalDate(), geboekt.toLocalTime());

        tester.startPage(DatumKiezenPage.class, dossierParams(dossierId));
        // Zoals een browser: anders weigert Wicket's CSRF-bescherming de POST.
        tester.getRequest().setHeader("Origin", "http://localhost");
        formTester("datumKiezenForm").submit();

        tester.assertRenderedPage(DeDagPage.class);
        assertThat(marriageIntakeService.findDatumTijdHuwelijk(dossierId)).isEqualTo(geboekt);
    }

    @ParameterizedTest
    @CsvSource({"KLEIN", "MIDDELGROOT"})
    @WithMockUser(username = "999990007", roles = "BURGER")
    void dagstapBevestigtDatumEnGaatNaarGegevens(CeremonieSoort soort) {
        long locatieId = vindGekoppeldeLocatieId(soort);
        maakBeschikbaarheid(locatieId, soort, DayOfWeek.MONDAY,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 10);
        UUID dossierId = maakDossier(soort);
        LocalDateTime geboekt = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();
        marriageIntakeService.slaAfspraakOp(dossierId, geboekt.toLocalDate(), geboekt.toLocalTime());

        tester.startPage(DeDagPage.class, dossierParams(dossierId));
        tester.getRequest().setHeader("Origin", "http://localhost");
        formTester("datumKiezenForm").submit();

        tester.assertRenderedPage(JullieGegevensPage.class);
        assertThat(marriageIntakeService.findDatumTijdHuwelijk(dossierId)).isEqualTo(geboekt);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Hulpmethoden
    // ──────────────────────────────────────────────────────────────────────────

    private long vindGekoppeldeLocatieId(CeremonieSoort soort) {
        return marriageIntakeService.findAllMarriageTypes().stream()
                .filter(mt -> mt.soort() == soort)
                .map(IntakeMarriageTypeDto::locatieId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Geen locatie gekoppeld aan " + soort));
    }

    @Test
    @WithMockUser(username = "999990019", roles = "BURGER")
    void volDossierVanIemandAnders_stuurtDoorNaarEigenDossier() {
        UUID eigenDossierId = maakDossier(CeremonieSoort.KLEIN);
        UUID anderDossierId = maakDossierVoor("999990007");
        marriageIntakeService.acceptInvitation(anderDossierId, new BurgerServiceNummer("999990202"));

        tester.startPage(DatumKiezenPage.class, dossierParams(anderDossierId));

        tester.assertRenderedPage(DeDagPage.class);
        // De pagina toont het eigen dossier van de burger
        assertThat(((DeDagPage) tester.getLastRenderedPage()).dossierId).isEqualTo(eigenDossierId);
        tester.assertContains("Daarom ziet u nu uw eigen aanvraag");
    }

    @Test
    @WithMockUser(username = "999990020", roles = "BURGER")
    void volDossierVanAnderen_zonderEigenDossier_wordtGeweigerd() {
        UUID anderDossierId = maakDossierVoor("999990007");
        marriageIntakeService.acceptInvitation(anderDossierId, new BurgerServiceNummer("999990202"));

        tester.startPage(DatumKiezenPage.class, dossierParams(anderDossierId));

        tester.assertRenderedPage(MarriageIntakePage.class);
        tester.assertContains("U mag deze aanvraag niet bekijken");
    }

    @Test
    @WithMockUser(username = "999990020", roles = "BURGER")
    void dossierMetPlekVoorPartner_toontEerstUitnodiging() {
        UUID anderDossierId = maakDossierVoor("999990007");

        tester.startPage(DatumKiezenPage.class, dossierParams(anderDossierId));

        tester.assertRenderedPage(DossierUitnodigingPage.class);
        assertThat(marriageIntakeService.findPartnerGegevens(anderDossierId)).hasSize(1);
    }

    @Test
    @WithMockUser(username = "999990019", roles = "BURGER")
    void zonderDossierId_metEigenDossier_toontStartpaginaVanEigenDossier() {
        maakDossier(CeremonieSoort.KLEIN);

        tester.startPage(DatumKiezenPage.class, new PageParameters());

        tester.assertRenderedPage(MarriageIntakePage.class);
        // "Verder naar Mijn dag" is only shown when the citizen's own dossier was found
        tester.assertVisible(VERDER_CONTAINER);
    }

    @Test
    @WithMockUser(username = "999990020", roles = "BURGER")
    void zonderDossierId_zonderEigenDossier_toontStartpagina() {
        tester.startPage(DatumKiezenPage.class, new PageParameters());

        tester.assertRenderedPage(MarriageIntakePage.class);
        tester.assertInvisible(VERDER_CONTAINER);
    }

    private UUID maakDossierVoor(String bsn) {
        return marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), null, new BurgerServiceNummer(bsn)));
    }

    private static PageParameters dossierParams(UUID dossierId) {
        PageParameters params = new PageParameters();
        params.add("dossierId", dossierId.toString());
        return params;
    }

    /** Dossier van de ingelogde burger (zie {@code @WithMockUser}), zoals de intake het aanmaakt. */
    private UUID maakDossier(CeremonieSoort soort) {
        BurgerServiceNummer ingelogd = new BurgerServiceNummer(
                requireNonNull(SecurityContextHolder.getContext().getAuthentication()).getName());
        return marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, soort), null, ingelogd));
    }

    private void maakBeschikbaarheid(long locatieId, CeremonieSoort type,
                                     DayOfWeek dag, LocalTime start, LocalTime eind, int duur) {
        maakBeschikbaarheid(locatieId, type, dag, start, eind, duur, LocalDate.now().minusMonths(1));
    }

    private void maakBeschikbaarheid(long locatieId, CeremonieSoort type,
                                     DayOfWeek dag, LocalTime start, LocalTime eind, int duur,
                                     LocalDate vanaf) {
        locationAdministrationService.createBeschikbaarheid(new CreateBeschikbaarheidDto(
                locatieId, type, dag, start, eind, duur, Bedrag.ZERO,
                vanaf, LocalDate.now().plusYears(2)));
    }
}
