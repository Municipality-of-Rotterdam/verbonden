package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierWorkflowService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ToewijzingDto;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateLocatieDto;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BeschikbareLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveVrijeTrouwlocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.VrijeTrouwlocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.application.MarriageTypeAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ChangeMarriageTypeDto;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;

/**
 * De vrije locatie bij een grote ceremonie: altijd te kiezen, op elk tijdstip binnen een tarief, nooit bezet door
 * een ander paar. De klok staat vast, zodat de feestdagen en de planningsperiode niet van de testdatum afhangen.
 */
@VerbondenIntegrationTest
@Transactional
class VrijeLocatieIntegrationTest {

    private static final LocalDate VANDAAG = LocalDate.of(2026, 4, 1);
    /** Een gewone maandag binnen de planningsperiode. */
    private static final LocalDate MAANDAG = LocalDate.of(2026, 5, 4);
    /** Koningsdag 2026 valt op een maandag. */
    private static final LocalDate KONINGSDAG = LocalDate.of(2026, 4, 27);
    private static final LocalDate BEGIN = LocalDate.of(2016, 1, 1);
    private static final LocalDate EINDE = LocalDate.of(2099, 12, 31);

    @Autowired
    private InstelbareKlok klok;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private DossierWorkflowService dossierWorkflowService;

    @Autowired
    private MarriageTypeAdministrationService marriageTypeAdministrationService;

    @PersistenceContext
    private EntityManager entityManager;

    private long vrijeLocatieId;

    @BeforeEach
    void setUp() {
        klok.zetOp(VANDAAG);
        for (ListLocatieDto locatie : locationAdministrationService.findAllLocaties()) {
            locationAdministrationService.findBeschikbaarheden(locatie.id())
                    .forEach(b -> locationAdministrationService.deleteBeschikbaarheid(b.id()));
            locationAdministrationService.findNietBeschikbareDagen(locatie.id())
                    .forEach(d -> locationAdministrationService.deleteNietBeschikbareDag(d.id()));
        }
        vrijeLocatieId = locationAdministrationService.findAllLocaties().stream()
                .filter(ListLocatieDto::vrijeLocatie)
                .findFirst().orElseThrow().id();
        maakTarief(vrijeLocatieId, LocalTime.MIDNIGHT, LocalTime.of(9, 0), "2168.60");
        maakTarief(vrijeLocatieId, LocalTime.of(9, 0), LocalTime.of(17, 0), "770.90");
        maakTarief(vrijeLocatieId, LocalTime.of(17, 0), LocalTime.of(21, 0), "1084.30");
        maakTarief(vrijeLocatieId, LocalTime.of(21, 0), LocalTime.of(23, 59), "2168.60");
    }

    @AfterEach
    void zetKlokTerug() {
        klok.zetTerug();
    }

    @Test
    void vrijeLocatie_rekentHetTariefVanHetTijdvakEnOpEenFeestdagHetHoogsteDagtarief() {
        long zaalId = nieuweZaal("Andere trouwzaal");
        maakBeschikbaarheid(zaalId, LocalTime.of(10, 0), LocalTime.of(11, 0), 60, Bedrag.ZERO);

        UUID dossierId = maakDossier();
        marriageIntakeService.slaVrijeTrouwlocatieOp(dossierId, gegevens("Eigen zaal", "Rotterdam"));
        marriageIntakeService.slaAfspraakOp(dossierId, MAANDAG, LocalTime.of(10, 0));
        assertThat(marriageIntakeService.findBeschikbareLocaties(dossierId))
                .extracting(BeschikbareLocatieDto::id)
                .contains(vrijeLocatieId, zaalId);
        DossierSamenvattingDto dossier = marriageIntakeService.findByDossierId(dossierId);
        assertThat(dossier.locatiePrijs()).isEqualTo(Bedrag.of("770.90"));
        assertThat(dossier.extras()).isEmpty();
        assertThat(dossier.totalPrijs()).isEqualTo(Bedrag.of("770.90"));

        UUID feestdagDossierId = maakDossier();
        marriageIntakeService.slaVrijeTrouwlocatieOp(feestdagDossierId, gegevens("Andere zaal", "Rotterdam"));
        marriageIntakeService.slaAfspraakOp(feestdagDossierId, KONINGSDAG, LocalTime.of(10, 0));
        assertThat(locatiekosten(feestdagDossierId)).isEqualTo(Bedrag.of("2168.60"));
    }

    @Test
    void locatieWijzigen_behoudtAfspraakEnBerekentPrijsOpnieuw() {
        long eersteZaalId = nieuweZaal("Eerste zaal");
        long tweedeZaalId = nieuweZaal("Tweede zaal");
        maakBeschikbaarheid(eersteZaalId, LocalTime.of(9, 0), LocalTime.of(10, 0), 60, Bedrag.of("100.00"));
        maakBeschikbaarheid(tweedeZaalId, LocalTime.of(9, 0), LocalTime.of(10, 0), 60, Bedrag.of("200.00"));

        UUID dossierId = maakDossier();
        marriageIntakeService.kiesLocatie(dossierId, eersteZaalId);
        marriageIntakeService.slaAfspraakOp(dossierId, MAANDAG, LocalTime.of(9, 0));

        marriageIntakeService.kiesLocatie(dossierId, tweedeZaalId);
        assertThat(marriageIntakeService.findByDossierId(dossierId).datumTijdHuwelijk())
                .isEqualTo(MAANDAG.atTime(9, 0));
        assertThat(locatiekosten(dossierId)).isEqualTo(Bedrag.of("200.00"));

        marriageIntakeService.slaVrijeTrouwlocatieOp(dossierId, gegevens("Eigen zaal", "Straat 1"));
        assertThat(marriageIntakeService.findByDossierId(dossierId).datumTijdHuwelijk())
                .isEqualTo(MAANDAG.atTime(9, 0));
        assertThat(locatiekosten(dossierId)).isEqualTo(Bedrag.of("770.90"));
    }

    @Test
    void vrijeLocatie_isTeKiezenOpEenTijdBuitenHetUurrooster() {
        long zaalId = nieuweZaal("Zaal met kwartieren");
        maakBeschikbaarheid(zaalId, LocalTime.of(10, 15), LocalTime.of(10, 30), 15, Bedrag.of("100.00"));
        UUID dossierId = maakDossier();
        marriageIntakeService.kiesLocatie(dossierId, zaalId);
        marriageIntakeService.slaAfspraakOp(dossierId, MAANDAG, LocalTime.of(10, 15));

        assertThat(marriageIntakeService.findBeschikbareLocaties(dossierId))
                .filteredOn(BeschikbareLocatieDto::vrijeLocatie)
                .singleElement()
                .extracting(BeschikbareLocatieDto::prijs)
                .isEqualTo(Bedrag.of("770.90"));

        marriageIntakeService.slaVrijeTrouwlocatieOp(dossierId, gegevens("Eigen zaal", "Straat 1"));
        assertThat(marriageIntakeService.findByDossierId(dossierId).datumTijdHuwelijk())
                .isEqualTo(MAANDAG.atTime(10, 15));
        assertThat(locatiekosten(dossierId)).isEqualTo(Bedrag.of("770.90"));
    }

    @Test
    void vrijeLocatie_isNooitBezetDoorEenAnderPaar() {
        UUID eerste = maakDossier();
        marriageIntakeService.slaVrijeTrouwlocatieOp(eerste, gegevens("Tuin", "Straat 1"));
        marriageIntakeService.slaAfspraakOp(eerste, MAANDAG, LocalTime.of(10, 0));

        UUID tweede = maakDossier();
        marriageIntakeService.slaVrijeTrouwlocatieOp(tweede, gegevens("Strand", "Strandweg 2"));
        assertThat(marriageIntakeService.findBeschikbareTijden(tweede, MAANDAG)).contains(LocalTime.of(10, 0));
        marriageIntakeService.slaAfspraakOp(tweede, MAANDAG, LocalTime.of(10, 0));

        assertThat(marriageIntakeService.findByDossierId(tweede).datumTijdHuwelijk())
                .isEqualTo(MAANDAG.atTime(10, 0));
    }

    @Test
    void zonderTijdslot_isDeVrijeLocatieOokTeKiezenAlsDeGroteCeremonieAanEenZaalIsGekoppeld() {
        long zaalId = nieuweZaal("Vaste zaal");
        maakBeschikbaarheid(zaalId, LocalTime.of(10, 0), LocalTime.of(11, 0), 60, Bedrag.ZERO);
        koppelGroteCeremonieAan(zaalId);

        UUID dossierId = maakDossier();

        assertThat(marriageIntakeService.findBeschikbareLocaties(dossierId))
                .extracting(BeschikbareLocatieDto::id)
                .containsExactlyInAnyOrder(vrijeLocatieId, zaalId);
    }

    @Test
    void opnieuwOpslaan_werktDeGegevensBijEnVraagtAlleenBijEenWijzigingEenNieuweBeoordeling() {
        UUID dossierId = maakDossier();
        marriageIntakeService.slaVrijeTrouwlocatieOp(dossierId, gegevens("Tuin", "Straat 1"));
        entityManager.flush();
        dossierAdministrationService.keurVrijeTrouwlocatieGoed(dossierId);

        marriageIntakeService.slaVrijeTrouwlocatieOp(dossierId, gegevens(" Tuin ", "Straat 1"));
        entityManager.flush();
        assertThat(vrijeLocatie(dossierId).goedgekeurd()).isTrue();

        marriageIntakeService.slaVrijeTrouwlocatieOp(dossierId, gegevens("Tuin", "Straat 2"));
        entityManager.flush();
        assertThat(vrijeLocatie(dossierId).adres()).isEqualTo("Straat 2");
        assertThat(vrijeLocatie(dossierId).goedgekeurd()).isFalse();
    }

    /**
     * Indienen na betaling en een workflowactie in beheer laden het dossier opnieuw met een lock. Een eigen locatie
     * hangt als één-op-één-relatie aan het dossier en mag dat niet laten mislukken.
     */
    @Test
    @WithMockUser(username = "beheerder", roles = Roles.BEHEER)
    void dossierMetEigenLocatieIsInTeDienenEnToeTeWijzen() {
        UUID dossierId = maakDossier();
        marriageIntakeService.slaVrijeTrouwlocatieOp(dossierId, gegevens("Eigen zaal", "Rotterdam"));
        entityManager.flush();
        entityManager.clear();

        assertThat(marriageIntakeService.dienInNaBetaling(dossierId)).isTrue();
        entityManager.flush();
        entityManager.clear();
        dossierWorkflowService.wijsToe(List.of(new ToewijzingDto(dossierId, "behandelaar", null)));

        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.TOEGEWEZEN);
    }

    private UUID maakDossier() {
        return marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT), null, null));
    }

    private long nieuweZaal(String naam) {
        return locationAdministrationService.create(new CreateLocatieDto(naam, null, null, null, false));
    }

    private void maakTarief(long locatieId, LocalTime van, LocalTime tot, String prijs) {
        maakBeschikbaarheid(locatieId, van, tot, 60, Bedrag.of(prijs));
    }

    private void maakBeschikbaarheid(long locatieId, LocalTime van, LocalTime tot, int duur, Bedrag prijs) {
        locationAdministrationService.createBeschikbaarheid(new CreateBeschikbaarheidDto(
                locatieId, CeremonieSoort.GROOT, DayOfWeek.MONDAY, van, tot, duur, prijs, BEGIN, EINDE));
    }

    private void koppelGroteCeremonieAan(long locatieId) {
        long groteCeremonieId = marriageTypeAdministrationService.findAll().stream()
                .filter(type -> type.soort() == CeremonieSoort.GROOT)
                .findFirst().orElseThrow().id();
        ChangeMarriageTypeDto type = marriageTypeAdministrationService.findById(groteCeremonieId).orElseThrow();
        marriageTypeAdministrationService.update(new ChangeMarriageTypeDto(type.id(), type.soort(), type.titel(),
                type.tekst(), type.prijs(), type.url(), locatieId, type.active()));
    }

    private static SaveVrijeTrouwlocatieDto gegevens(String naam, String adres) {
        return new SaveVrijeTrouwlocatieDto(naam, adres, new Telefoonnummer("0101234567"), null);
    }

    private Bedrag locatiekosten(UUID dossierId) {
        return marriageIntakeService.findByDossierId(dossierId).locatiePrijs();
    }

    private VrijeTrouwlocatieDto vrijeLocatie(UUID dossierId) {
        return marriageIntakeService.findVrijeTrouwlocatie(dossierId).orElseThrow();
    }
}
