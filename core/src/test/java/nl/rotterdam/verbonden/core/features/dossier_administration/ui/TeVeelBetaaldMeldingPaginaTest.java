package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeExtrasDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBaliebetalingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.application.MarriageTypeAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ListMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.application.TrouwboekjeAdministrationService;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.CreateTrouwboekjeDto;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import org.apache.wicket.feedback.DefaultCleanupFeedbackMessageFilter;
import org.apache.wicket.util.tester.FormTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Maakt een medewerker een betaald dossier goedkoper, dan ziet hij direct na het opslaan één keer dat het paar te
 * veel heeft betaald en dat het terugbetalen buiten Verbonden om gaat.
 */
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.MEDEWERKER)
class TeVeelBetaaldMeldingPaginaTest extends BaseWicketTest {

    private static final String MELDING = "te veel betaald. Verbonden betaalt dit niet zelf terug.";
    private static final CreateBaliebetalingDto BETAALBEWIJS = new CreateBaliebetalingDto("kassabon.pdf",
            "%PDF-1.4 kassabon".getBytes(StandardCharsets.US_ASCII));
    private static final Bedrag AKTE_2026 = Bedrag.of("17.80");

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private MarriageTypeAdministrationService marriageTypeAdministrationService;

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Autowired
    private TrouwboekjeAdministrationService trouwboekjeAdministrationService;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private InstelbareKlok klok;

    @BeforeEach
    void zetKlokVast() {
        klok.zetOp(LocalDate.of(2026, 11, 2));
    }

    @AfterEach
    void zetKlokTerug() {
        klok.zetTerug();
    }

    @Test
    void extraWeghalen_meldtEenmaligHoeveelTeVeelIsBetaald() {
        UUID dossierId = betaaldDossierMetAkte();

        slaExtrasOp(dossierId, false, null, false);

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).contains(melding(AKTE_2026));
        // Eenmalig: bij het opnieuw openen staat alleen nog de vaste tekst op de kostentab. Wicket ruimt getoonde
        // meldingen op aan het eind van het request; WicketTester zet dat uit (ook voor de gedeelde applicatie in
        // volgende tests), dus doe het hier zelf, met het standaardfilter van Wicket.
        tester.getSession().getFeedbackMessages().clear(new DefaultCleanupFeedbackMessageFilter());
        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.KOSTEN));
        assertThat(tester.getLastResponseAsString())
                .doesNotContain(MELDING)
                .contains("Er is " + DossierDetailPage.prijs(AKTE_2026) + " meer betaald dan het dossier nu kost");
    }

    @Test
    void ceremonieVanStandaardNaarGratis_meldtHetBetaaldeVerschil() {
        UUID dossierId = betaaldDossierMetAkte();
        maakBeschikbaarheid(locatieVan(CeremonieSoort.MIDDELGROOT), CeremonieSoort.MIDDELGROOT,
                LocalTime.of(9, 0), Bedrag.of("216.60"));
        dossierAdministrationService.updateCeremonie(dossierId, new ChangeCeremonieDto(RegistratieType.HUWELIJK,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT), CeremonieTaal.NEDERLANDS, 6,
                null, null));
        Bedrag meerprijs = betaalBetaalmutatieAanDeBalie(dossierId);

        tester.startPage(DossierCeremonieUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        FormTester form = formTester("ceremonieForm");
        form.select(veld("ceremonieForm", "huwelijkstype"), indexVanSoort(CeremonieSoort.KLEIN));
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("ceremonieForm", "opslaan"));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).contains(melding(meerprijs));
    }

    @Test
    void afspraakNaarGoedkoperTijdslot_meldtHetBetaaldeVerschil() {
        UUID dossierId = betaaldDossierMetAkte();
        maakBeschikbaarheid(locatieVan(CeremonieSoort.KLEIN), CeremonieSoort.KLEIN, LocalTime.of(14, 0),
                Bedrag.of("50.00"));
        LocalDateTime gratisTijdslot = dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk();
        dossierAdministrationService.updateAfspraak(dossierId, gratisTijdslot.toLocalDate(), LocalTime.of(14, 0));
        Bedrag meerprijs = betaalBetaalmutatieAanDeBalie(dossierId);

        tester.startPage(DossierAfspraakUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        FormTester form = formTester("afspraakForm");
        form.setValue(veld("afspraakForm", "startTijd"), gratisTijdslot.toLocalTime().toString());
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("afspraakForm", "opslaan"));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).contains(melding(meerprijs));
    }

    @Test
    void duurder_geenMelding() {
        UUID dossierId = betaaldDossierMetAkte();

        slaExtrasOp(dossierId, false, nieuwTrouwboekje(), true);

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).doesNotContain(MELDING);
    }

    @Test
    void alTeVeelBetaaldMetHetzelfdeBedrag_geenNieuweMelding() {
        UUID dossierId = betaaldDossierMetAkte();
        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(false, false, null, false));

        slaExtrasOp(dossierId, true, null, false);

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).doesNotContain(MELDING);
    }

    @Test
    void alTeVeelBetaaldEnHetBedragVerandert_meldtHetNieuweBedrag() {
        long trouwboekje = nieuwTrouwboekje();
        UUID dossierId = testData.maakCompleetDossier();
        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(false, false, trouwboekje, true));
        dossierAdministrationService.createBaliebetaling(dossierId, BETAALBEWIJS);
        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(false, false, trouwboekje, false));

        slaExtrasOp(dossierId, false, null, false);

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).contains(melding(AKTE_2026.plus(Bedrag.of("42.50"))));
    }

    @Test
    void ceremonieWaardoorDeAfspraakVervalt_geenMeldingTotEenNieuweTijdIsGekozen() {
        UUID dossierId = betaaldDossierMetAkte();
        LocalDateTime kleinTijdslot = dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk();
        Bedrag middelgroot = betaaldMiddelgrootOm(dossierId, kleinTijdslot.toLocalDate(), LocalTime.of(14, 0));

        // Om 14:00 is er geen tijdslot voor een klein huwelijk: de afspraak vervalt
        tester.startPage(DossierCeremonieUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        FormTester form = formTester("ceremonieForm");
        form.select(veld("ceremonieForm", "huwelijkstype"), indexVanSoort(CeremonieSoort.KLEIN));
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("ceremonieForm", "opslaan"));

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString())
                .contains("De afspraak is vervallen")
                .doesNotContain(MELDING);
        tester.getSession().getFeedbackMessages().clear(new DefaultCleanupFeedbackMessageFilter());
        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(dossierId, DossierTab.KOSTEN));
        assertThat(tester.getLastResponseAsString())
                .contains("Er is geen datum en tijd gekozen")
                .doesNotContain("meer betaald dan het dossier nu kost");

        // Het bedrag zonder afspraak (216,60) is toevallig gelijk aan het bedrag met de nieuwe tijd: toch een melding
        kiesAfspraak(dossierId, kleinTijdslot);

        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).contains(melding(middelgroot));
    }

    private static String melding(Bedrag bedrag) {
        return "Het paar heeft nu " + DossierDetailPage.prijs(bedrag) + " " + MELDING;
    }

    private void slaExtrasOp(UUID dossierId, boolean ringenUitwisselen, Long trouwboekje, boolean internationaleAkte) {
        tester.startPage(DossierExtrasUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        FormTester form = formTester("extrasForm");
        form.setValue(veld("extrasForm", "ringenUitwisselen"), ringenUitwisselen);
        form.setValue(veld("extrasForm", "trouwboekje"), trouwboekje == null ? "" : trouwboekje.toString());
        form.setValue(veld("extrasForm", "internationaleAkte"), internationaleAkte);
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("extrasForm", "opslaan"));
    }

    /** Een klein huwelijk met een internationale akte, aan de balie betaald en dus ingediend. */
    private UUID betaaldDossierMetAkte() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        dossierAdministrationService.createBaliebetaling(dossierId, BETAALBEWIJS);
        return dossierId;
    }

    /**
     * Maakt het dossier een middelgroot huwelijk op het gegeven tijdstip en betaalt de meerprijs aan de balie.
     *
     * @return de meerprijs
     */
    private Bedrag betaaldMiddelgrootOm(UUID dossierId, LocalDate datum, LocalTime tijd) {
        maakBeschikbaarheid(locatieVan(CeremonieSoort.MIDDELGROOT), CeremonieSoort.MIDDELGROOT, tijd,
                Bedrag.of("216.60"));
        // Om de tijd van het kleine huwelijk is er geen tijdslot voor middelgroot: de afspraak vervalt
        dossierAdministrationService.updateCeremonie(dossierId, new ChangeCeremonieDto(RegistratieType.HUWELIJK,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT), CeremonieTaal.NEDERLANDS, 6,
                null, null));
        dossierAdministrationService.updateAfspraak(dossierId, datum, tijd);
        return betaalBetaalmutatieAanDeBalie(dossierId);
    }

    /** Kiest via de pagina een datum en tijd; zonder afspraak verschijnen de tijden pas na het kiezen van de datum. */
    private void kiesAfspraak(UUID dossierId, LocalDateTime tijdstip) {
        tester.startPage(DossierAfspraakUpdatePage.class, DossierBeheerBasePage.parametersVoor(dossierId));
        String datum = veld("afspraakForm", "datum");
        formTester("afspraakForm").setValue(datum, tijdstip.toLocalDate().toString());
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        tester.executeAjaxEvent(pad("afspraakForm") + ":" + datum, "change");

        FormTester form = formTester("afspraakForm");
        form.setValue(datum, tijdstip.toLocalDate().toString());
        form.setValue(veld("afspraakForm", "startTijd"), tijdstip.toLocalTime().toString());
        tester.addRequestHeader("sec-fetch-site", "same-origin");
        form.submit(veld("afspraakForm", "opslaan"));
    }

    /** Betaalt de enige betaalmutatie aan de balie. */
    private Bedrag betaalBetaalmutatieAanDeBalie(UUID dossierId) {
        ListBetaalmutatieDto mutatie = dossierAdministrationService.findDetail(dossierId).betaalmutaties()
                .getFirst();
        assertThat(mutatie.bedrag().isPositive()).isTrue();
        dossierAdministrationService.createBaliebetaling(dossierId, mutatie.id(), BETAALBEWIJS);
        return mutatie.bedrag();
    }

    private long nieuwTrouwboekje() {
        return trouwboekjeAdministrationService.create(new CreateTrouwboekjeDto(
                "Linnen trouwboekje", null, "/trouwboekjes/linnen.webp", Bedrag.of("42.50"), null, null));
    }

    private long locatieVan(CeremonieSoort soort) {
        return marriageIntakeService.findAllMarriageTypes().stream()
                .filter(type -> type.soort() == soort)
                .map(IntakeMarriageTypeDto::locatieId)
                .findFirst()
                .orElseThrow();
    }

    private int indexVanSoort(CeremonieSoort soort) {
        List<ListMarriageTypeDto> typen = marriageTypeAdministrationService.findAll();
        return typen.indexOf(typen.stream().filter(t -> t.soort() == soort).findFirst().orElseThrow());
    }

    /** Elke dag een uur lang tijdsloten van 10 minuten. */
    private void maakBeschikbaarheid(long locatieId, CeremonieSoort soort, LocalTime van, Bedrag prijs) {
        for (DayOfWeek dag : DayOfWeek.values()) {
            locationAdministrationService.createBeschikbaarheid(new CreateBeschikbaarheidDto(locatieId, soort, dag,
                    van, van.plusHours(1), 10, prijs, LocalDate.of(2026, 10, 1), LocalDate.of(2028, 12, 31)));
        }
    }
}
