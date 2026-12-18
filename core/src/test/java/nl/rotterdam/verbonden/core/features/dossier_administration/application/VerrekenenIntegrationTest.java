package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.betaling_administration.domain.ListBetalingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BaliebetalingNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeExtrasDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBaliebetalingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListBetaalmutatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.OnlineBetalenService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetaalmutatieNietTeBetalenException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetaaloverzichtDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TeBetalenDto;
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

import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Heeft het paar te veel betaald, dan wordt dat verrekend met de betaalmutaties die nog open staan. Het paar betaalt
 * alleen wat daarna nog over is; beheer en burger zien hetzelfde bedrag.
 */
@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.MEDEWERKER)
class VerrekenenIntegrationTest {

    private static final String RETOUR_URL = "https://verbonden.test/retour";
    private static final Bedrag AKTE_2026 = Bedrag.of("17.80");
    private static final CreateBaliebetalingDto BETAALBEWIJS = new CreateBaliebetalingDto("kassabon.pdf",
            "%PDF-1.4 kassabon".getBytes(StandardCharsets.US_ASCII));

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private OnlineBetalenService onlineBetalenService;

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Autowired
    private BetaalUitslagVerwerker verwerker;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private TestOnlineBetaalService betaalprovider;

    @Autowired
    private InstelbareKlok klok;

    @BeforeEach
    void zetKlokVast() {
        klok.zetOp(LocalDate.of(2026, 11, 2));
    }

    @AfterEach
    void opruimen() {
        betaalprovider.reset();
        klok.zetTerug();
    }

    @Test
    void mutatieKleinerDanTeVeelBetaald_isVerrekendEnNietTeBetalen() {
        UUID dossierId = akteBetaaldEnWeggehaald();

        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Extra kopie akte", Bedrag.of("10.00")));

        assertThat(onlineBetalenService.findTeBetalen(dossierId)).isEmpty();
        BetaaloverzichtDto overzicht = onlineBetalenService.findBetaaloverzicht(dossierId);
        assertThat(overzicht.open()).isEqualTo(Bedrag.ZERO);
        assertThat(overzicht.stand()).isEqualTo(BetaaloverzichtDto.Stand.BETAALD);
        assertThatThrownBy(() -> onlineBetalenService.startMutatieBetaling(dossierId, mutatieId, BSN_PARTNER_1,
                RETOUR_URL)).isInstanceOf(BetaalmutatieNietTeBetalenException.class);
        assertThat(betaalprovider.opdrachten()).isEmpty();

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        ListBetaalmutatieDto mutatie = detail.betaalmutaties().getFirst();
        assertThat(mutatie.betaald()).isFalse();
        assertThat(mutatie.verrekend()).isEqualTo(Bedrag.of("10.00"));
        assertThat(mutatie.teBetalen()).isEqualTo(Bedrag.ZERO);
        // 17,80 betaald, het dossier kost nu 10,00: de mutatie telt mee
        assertThat(detail.teVeelBetaald()).isEqualTo(Bedrag.of("7.80"));
        assertThat(dossierAdministrationService.findTeVeelBetaald(dossierId)).contains(Bedrag.of("7.80"));

        assertThatThrownBy(() -> dossierAdministrationService.createBaliebetaling(dossierId, mutatieId,
                BETAALBEWIJS)).isInstanceOf(BaliebetalingNietMogelijkException.class);
    }

    @Test
    void mutatieGroterDanTeVeelBetaald_alleenHetRestantIsOnlineTeBetalen() {
        UUID dossierId = akteBetaaldEnWeggehaald();
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Trouwboekje bijbesteld", Bedrag.of("25.60")));
        Bedrag restant = Bedrag.of("25.60").minus(AKTE_2026);

        assertThat(onlineBetalenService.findTeBetalen(dossierId))
                .containsExactly(new TeBetalenDto(mutatieId, "Trouwboekje bijbesteld", restant, AKTE_2026, false));
        assertThat(onlineBetalenService.findBetaaloverzicht(dossierId).open()).isEqualTo(restant);
        ListBetaalmutatieDto inBeheer = dossierAdministrationService.findDetail(dossierId).betaalmutaties()
                .getFirst();
        assertThat(inBeheer.verrekend()).isEqualTo(AKTE_2026);
        assertThat(inBeheer.teBetalen()).isEqualTo(restant);

        onlineBetalenService.startMutatieBetaling(dossierId, mutatieId, BSN_PARTNER_1, RETOUR_URL);
        assertThat(betaalprovider.laatsteOpdracht().bedrag()).isEqualTo(restant);
        verwerker.verwerkUitslag(new BetaalUitslagMelding(betaalprovider.laatsteOpdracht().betalingskenmerk(),
                null, restant, BetaalUitslag.GELUKT));

        assertThat(onlineBetalenService.findTeBetalen(dossierId)).isEmpty();
        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.betaalmutaties().getFirst().betaald()).isTrue();
        assertThat(detail.betaalmutaties().getFirst().teBetalen()).isEqualTo(Bedrag.ZERO);
        assertThat(detail.teVeelBetaald()).isNull();
        assertThat(onlineBetalenService.findBetaaloverzicht(dossierId).betaald())
                .isEqualTo(AKTE_2026.plus(restant));
    }

    @Test
    void mutatieGroterDanTeVeelBetaald_aanDeBalieAlleenHetRestant() {
        UUID dossierId = akteBetaaldEnWeggehaald();
        long mutatieId = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Trouwboekje bijbesteld", Bedrag.of("25.60")));

        dossierAdministrationService.createBaliebetaling(dossierId, mutatieId, BETAALBEWIJS);

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.betalingen()).extracting(ListBetalingDto::bedrag)
                .containsExactly(AKTE_2026, Bedrag.of("7.80"));
        assertThat(detail.betaalmutaties().getFirst().betaald()).isTrue();
        assertThat(detail.teVeelBetaald()).isNull();
        assertThat(onlineBetalenService.findTeBetalen(dossierId)).isEmpty();
    }

    @Test
    void weerDuurderNaVerrekenen_hetVerschilIsWeerTeBetalen() {
        UUID dossierId = akteBetaaldEnWeggehaald();
        long handmatig = dossierAdministrationService.createBetaalmutatie(dossierId,
                new CreateBetaalmutatieDto("Extra kopie akte", Bedrag.of("10.00")));

        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(false, false, null, true));

        // Het dossier kost nu 17,80 + 10,00 en er is 17,80 betaald: 10,00 is te betalen, op de nieuwste mutatie
        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.teVeelBetaald()).isNull();
        assertThat(detail.betaalmutaties()).extracting(ListBetaalmutatieDto::teBetalen)
                .containsExactly(Bedrag.ZERO, Bedrag.of("10.00"));
        List<TeBetalenDto> teBetalen = onlineBetalenService.findTeBetalen(dossierId);
        assertThat(teBetalen).extracting(TeBetalenDto::bedrag).containsExactly(Bedrag.of("10.00"));
        assertThat(teBetalen.getFirst().betaalmutatieId()).isNotEqualTo(handmatig);
    }

    @Test
    void afspraakVervallen_geenTeVeelBetaaldTotErEenNieuweTijdIs() {
        UUID dossierId = betaaldDossierMetMiddelgrootTijdslot();
        LocalDateTime tijdstip = dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk();
        // Groot in een zaal zonder tijdsloten: de afspraak vervalt, en zonder afspraak kost de ceremonie niets
        long zaal = locationAdministrationService.create(new CreateLocatieDto("Testzaal", null, null, null, false));
        boolean afspraakBehouden = dossierAdministrationService.updateCeremonie(dossierId,
                new ChangeCeremonieDto(RegistratieType.HUWELIJK,
                        huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT), CeremonieTaal.NEDERLANDS, 6,
                        zaal, null));

        assertThat(afspraakBehouden).isFalse();
        assertThat(dossierAdministrationService.findTeVeelBetaald(dossierId)).isEmpty();
        assertThat(dossierAdministrationService.findDetail(dossierId).teVeelBetaald()).isNull();

        maakBeschikbaarheid(zaal, CeremonieSoort.GROOT, LocalTime.of(9, 0), Bedrag.of("100.00"));
        dossierAdministrationService.updateAfspraak(dossierId, tijdstip.toLocalDate(), tijdstip.toLocalTime());

        // Betaald 17,80 + 216,60; het kost nu 17,80 + 100,00
        assertThat(dossierAdministrationService.findTeVeelBetaald(dossierId)).contains(Bedrag.of("116.60"));
    }

    /** Een klein huwelijk met een internationale akte, aan de balie betaald, waarna de akte is weggehaald. */
    private UUID akteBetaaldEnWeggehaald() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        dossierAdministrationService.createBaliebetaling(dossierId, BETAALBEWIJS);
        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(false, false, null, false));
        assertThat(dossierAdministrationService.findTeVeelBetaald(dossierId)).contains(AKTE_2026);
        return dossierId;
    }

    /**
     * Een betaald klein huwelijk met akte, daarna naar middelgroot op dezelfde tijd: de meerprijs van 216,60 is
     * aan de balie betaald.
     */
    private UUID betaaldDossierMetMiddelgrootTijdslot() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        dossierAdministrationService.createBaliebetaling(dossierId, BETAALBEWIJS);
        maakBeschikbaarheid(locatieVan(CeremonieSoort.MIDDELGROOT), CeremonieSoort.MIDDELGROOT, LocalTime.of(9, 0),
                Bedrag.of("216.60"));
        dossierAdministrationService.updateCeremonie(dossierId, new ChangeCeremonieDto(RegistratieType.HUWELIJK,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT), CeremonieTaal.NEDERLANDS, 6,
                null, null));
        ListBetaalmutatieDto meerprijs = dossierAdministrationService.findDetail(dossierId).betaalmutaties()
                .getFirst();
        assertThat(meerprijs.bedrag()).isEqualTo(Bedrag.of("216.60"));
        dossierAdministrationService.createBaliebetaling(dossierId, meerprijs.id(), BETAALBEWIJS);
        return dossierId;
    }

    private long locatieVan(CeremonieSoort soort) {
        return marriageIntakeService.findAllMarriageTypes().stream()
                .filter(type -> type.soort() == soort)
                .map(IntakeMarriageTypeDto::locatieId)
                .findFirst()
                .orElseThrow();
    }

    /** Elke dag een uur lang tijdsloten van 10 minuten. */
    private void maakBeschikbaarheid(long locatieId, CeremonieSoort soort, LocalTime van, Bedrag prijs) {
        for (DayOfWeek dag : DayOfWeek.values()) {
            locationAdministrationService.createBeschikbaarheid(new CreateBeschikbaarheidDto(locatieId, soort, dag,
                    van, van.plusHours(1), 10, prijs, LocalDate.of(2026, 10, 1), LocalDate.of(2028, 12, 31)));
        }
    }
}
