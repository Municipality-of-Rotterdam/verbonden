package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeExtrasDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.OnlineBetalenService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetaaloverzichtDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveExtrasDto;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.application.TrouwboekjeAdministrationService;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.CreateTrouwboekjeDto;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.TestOnlineBetaalService;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagMelding;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagVerwerker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static org.assertj.core.api.Assertions.assertThat;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Wordt een ingediend dossier door een wijziging van een medewerker duurder, dan krijgt het paar het verschil als
 * betaalmutatie te betalen.
 */
@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.MEDEWERKER)
class AutomatischeBetaalmutatieIntegrationTest {

    private static final Bedrag AKTE_2026 = Bedrag.of("17.80");

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private OnlineBetalenService onlineBetalenService;

    @Autowired
    private TrouwboekjeAdministrationService trouwboekjeAdministrationService;

    @Autowired
    private BetaalUitslagVerwerker verwerker;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private TestOnlineBetaalService betaalprovider;

    @Autowired
    private InstelbareKlok klok;

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    private long linnen;
    private long luxe;

    @BeforeEach
    void trouwboekjes() {
        klok.zetOp(LocalDate.of(2026, 11, 2));
        linnen = trouwboekjeAdministrationService.create(new CreateTrouwboekjeDto(
                "Linnen trouwboekje", null, "/trouwboekjes/linnen.webp", Bedrag.of("42.50"), null, null));
        luxe = trouwboekjeAdministrationService.create(new CreateTrouwboekjeDto(
                "Luxe trouwboekje", null, "/trouwboekjes/luxe.webp", Bedrag.of("60.00"), null, null));
    }

    @AfterEach
    void opruimen() {
        betaalprovider.reset();
        klok.zetTerug();
    }

    @Test
    void alsnogInternationaleAkte_verschilIsTeBetalen() {
        UUID dossierId = betaaldDossierMet(new SaveExtrasDto(false, false, linnen, false));

        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(false, false, linnen, true));

        assertThat(betaalmutaties(dossierId))
                .extracting(ListBetaalmutatieDto::omschrijving, ListBetaalmutatieDto::bedrag,
                        ListBetaalmutatieDto::prijswijziging)
                .containsExactly(tuple("Internationale huwelijksakte", AKTE_2026, true));
        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.teVeelBetaald()).isNull();
        // Een prijswijziging zit al in de totaalprijs en telt in het totaal niet nog een keer mee
        assertThat(detail.handmatigeBetaalmutaties()).isEqualTo(Bedrag.ZERO);
        assertThat(detail.totaalMetBetaalmutaties()).isEqualTo(Bedrag.of("42.50").plus(AKTE_2026));
        assertThat(onlineBetalenService.findBetaaloverzicht(dossierId))
                .isEqualTo(new BetaaloverzichtDto(Bedrag.of("42.50"), AKTE_2026, Bedrag.ZERO, Bedrag.ZERO));
        assertThat(onlineBetalenService.findBetaaloverzicht(dossierId).stand())
                .isEqualTo(BetaaloverzichtDto.Stand.OPEN);
    }

    @Test
    void duurderTrouwboekje_alleenHetVerschilIsTeBetalen() {
        UUID dossierId = betaaldDossierMet(new SaveExtrasDto(false, false, linnen, false));

        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(false, false, luxe, false));

        assertThat(betaalmutaties(dossierId))
                .extracting(ListBetaalmutatieDto::omschrijving, ListBetaalmutatieDto::bedrag)
                .containsExactly(tuple("Luxe trouwboekje", Bedrag.of("17.50")));
        assertThat(dossierAdministrationService.findDetail(dossierId).teVeelBetaald()).isNull();
    }

    @Test
    void goedkoper_geenMutatieMaarWaarschuwing() {
        UUID dossierId = betaaldDossierMet(new SaveExtrasDto(false, false, luxe, false));

        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(false, false, linnen, false));

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.betaalmutaties()).isEmpty();
        assertThat(detail.teVeelBetaald()).isEqualTo(Bedrag.of("17.50"));
    }

    @Test
    void zonderPrijsverschil_geenMutatie() {
        UUID dossierId = betaaldDossierMet(new SaveExtrasDto(false, false, linnen, false));

        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(true, false, linnen, false));

        assertThat(betaalmutaties(dossierId)).isEmpty();
    }

    @Test
    void conceptDossier_geenMutatie() {
        UUID dossierId = testData.maakCompleetDossier();

        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(false, false, luxe, true));

        assertThat(betaalmutaties(dossierId)).isEmpty();
    }

    @Test
    void grotereCeremonie_opDezelfdeTijdVrij_afspraakWordtHerboektEnVerschilIsTeBetalen() {
        UUID dossierId = betaaldDossierMet(new SaveExtrasDto(false, false, linnen, false));
        DossierDetailDto voor = dossierAdministrationService.findDetail(dossierId);
        maakBeschikbaarheid(locatieVan(CeremonieSoort.MIDDELGROOT), CeremonieSoort.MIDDELGROOT, Bedrag.of("216.60"));

        boolean afspraakBehouden = dossierAdministrationService.updateCeremonie(dossierId,
                new ChangeCeremonieDto(RegistratieType.HUWELIJK,
                        huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT),
                        CeremonieTaal.NEDERLANDS, 6, null, null));

        DossierDetailDto na = dossierAdministrationService.findDetail(dossierId);
        assertThat(afspraakBehouden).isTrue();
        assertThat(na.datumTijdHuwelijk()).isEqualTo(voor.datumTijdHuwelijk());
        assertThat(na.locatieId()).isEqualTo(locatieVan(CeremonieSoort.MIDDELGROOT));
        assertThat(na.locatiePrijs().isPositive()).isTrue();
        assertThat(betaalmutaties(dossierId))
                .extracting(ListBetaalmutatieDto::omschrijving, ListBetaalmutatieDto::bedrag)
                .containsExactly(tuple("Ceremonie gewijzigd naar middelgroot",
                        na.totaalPrijs().minus(voor.totaalPrijs())));
    }

    @Test
    void andereCeremonie_geenTijdslotOpDezelfdeTijd_afspraakVervaltZonderBetaalmutatie() {
        UUID dossierId = betaaldDossierMet(new SaveExtrasDto(false, false, linnen, false));
        long zaal = nieuweZaal();

        boolean afspraakBehouden = dossierAdministrationService.updateCeremonie(dossierId,
                new ChangeCeremonieDto(RegistratieType.HUWELIJK,
                        huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT),
                        CeremonieTaal.NEDERLANDS, 6, zaal, null));

        DossierDetailDto na = dossierAdministrationService.findDetail(dossierId);
        assertThat(afspraakBehouden).isFalse();
        assertThat(na.datumTijdHuwelijk()).isNull();
        assertThat(na.locatiePrijs()).isNull();
        assertThat(betaalmutaties(dossierId)).isEmpty();
    }

    @Test
    void nieuweAfspraakNaVervallenAfspraak_alBetaaldSlottariefTeltMee() {
        UUID dossierId = betaaldDossierMet(new SaveExtrasDto(false, false, linnen, false));
        // Middelgroot op dezelfde tijd: herboekt, het slottarief komt als betaalmutatie open te staan
        maakBeschikbaarheid(locatieVan(CeremonieSoort.MIDDELGROOT), CeremonieSoort.MIDDELGROOT, Bedrag.of("216.60"));
        dossierAdministrationService.updateCeremonie(dossierId, new ChangeCeremonieDto(RegistratieType.HUWELIJK,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT), CeremonieTaal.NEDERLANDS, 6,
                null, null));
        Bedrag middelgrootTarief = dossierAdministrationService.findDetail(dossierId).locatiePrijs();
        LocalDateTime tijdstip = dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk();
        // Groot in een zaal zonder tijdsloten: de afspraak vervalt
        long zaal = nieuweZaal();
        dossierAdministrationService.updateCeremonie(dossierId, new ChangeCeremonieDto(RegistratieType.HUWELIJK,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT), CeremonieTaal.NEDERLANDS, 6,
                zaal, null));
        maakBeschikbaarheid(zaal, CeremonieSoort.GROOT, Bedrag.of("624.40"));

        dossierAdministrationService.updateAfspraak(dossierId, tijdstip.toLocalDate(), tijdstip.toLocalTime());

        assertThat(dossierAdministrationService.findDetail(dossierId).locatiePrijs()).isEqualTo(Bedrag.of("624.40"));
        assertThat(betaalmutaties(dossierId))
                .extracting(ListBetaalmutatieDto::omschrijving, ListBetaalmutatieDto::bedrag)
                .containsExactly(
                        tuple("Ceremonie gewijzigd naar middelgroot", middelgrootTarief),
                        tuple("Afspraak verzet naar " + tijdstip.toLocalDate().format(
                                        DateTimeFormatter.ofPattern("dd-MM-yyyy")) + " " + tijdstip.toLocalTime(),
                                Bedrag.of("624.40").minus(middelgrootTarief)));
    }

    private long locatieVan(CeremonieSoort soort) {
        return marriageIntakeService.findAllMarriageTypes().stream()
                .filter(type -> type.soort() == soort)
                .map(IntakeMarriageTypeDto::locatieId)
                .findFirst()
                .orElseThrow();
    }

    private long nieuweZaal() {
        return locationAdministrationService.create(new CreateLocatieDto("Testzaal", null, null, null, false));
    }

    /** Elke dag van 9:00 tot 10:00 tijdsloten van 10 minuten, net als de tijdsloten van het kleine huwelijk. */
    private void maakBeschikbaarheid(long locatieId, CeremonieSoort soort, Bedrag prijs) {
        for (DayOfWeek dag : DayOfWeek.values()) {
            locationAdministrationService.createBeschikbaarheid(new CreateBeschikbaarheidDto(locatieId, soort, dag,
                    LocalTime.of(9, 0), LocalTime.of(10, 0), 10, prijs,
                    LocalDate.of(2026, 10, 1), LocalDate.of(2028, 12, 31)));
        }
    }

    /** Een compleet klein huwelijk met deze extra's, online betaald en dus ingediend. */
    private UUID betaaldDossierMet(SaveExtrasDto extras) {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.slaExtrasOp(dossierId, extras);
        onlineBetalenService.startBetaling(dossierId, BSN_PARTNER_1, "https://verbonden.test/retour");
        verwerker.verwerkUitslag(new BetaalUitslagMelding(betaalprovider.laatsteOpdracht().betalingskenmerk(), null, null, BetaalUitslag.GELUKT));
        return dossierId;
    }

    private List<ListBetaalmutatieDto> betaalmutaties(UUID dossierId) {
        return dossierAdministrationService.findDetail(dossierId).betaalmutaties();
    }
}
