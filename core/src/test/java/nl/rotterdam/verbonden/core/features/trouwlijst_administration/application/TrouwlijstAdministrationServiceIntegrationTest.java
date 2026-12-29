package nl.rotterdam.verbonden.core.features.trouwlijst_administration.application;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierWorkflowService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ToewijzingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain.ListTrouwlijstDossierDto;
import nl.rotterdam.verbonden.core.features.trouwlijst_administration.domain.TrouwlijstWeekDto;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.TestPersonLookupService;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static org.assertj.core.api.Assertions.assertThat;

@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class TrouwlijstAdministrationServiceIntegrationTest {

    @Autowired
    private TrouwlijstAdministrationService trouwlijstAdministrationService;

    @Autowired
    private DossierWorkflowService workflow;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private InstelbareKlok klok;

    @Autowired
    private TestPersonLookupService personLookupService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @AfterEach
    void zetTerug() {
        klok.zetTerug();
        personLookupService.setOnbereikbaar(false);
    }

    /** Alle zeven weekdagen rond een maandovergang, en een jaarovergang. */
    static Stream<LocalDate> testdatums() {
        return Stream.concat(
                Stream.iterate(LocalDate.of(2026, 10, 26), d -> d.plusDays(1)).limit(7),
                Stream.of(LocalDate.of(2026, 12, 31)));
    }

    @ParameterizedTest(name = "vandaag = {0}")
    @MethodSource("testdatums")
    void findWeken_beginntMetVorigeWeekEnTelt53Weken(LocalDate vandaag) {
        klok.zetOp(vandaag);
        LocalDate maandagDezeWeek = vandaag.minusDays(vandaag.getDayOfWeek().getValue() - 1);

        List<TrouwlijstWeekDto> weken = trouwlijstAdministrationService.findWeken();

        assertThat(weken).hasSize(53);
        assertThat(weken.getFirst().van()).isEqualTo(maandagDezeWeek.minusWeeks(1));
        assertThat(weken.getFirst().van().getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(weken.getFirst().tot()).isEqualTo(weken.getFirst().van().plusDays(6));
        assertThat(weken.get(1).van()).isEqualTo(maandagDezeWeek);
        assertThat(weken.getLast().van()).isEqualTo(maandagDezeWeek.plusWeeks(51));
    }

    @Test
    void findBevestigdeDossiers_toontAlleenCeremonieStatussenInDeWeek() {
        UUID dossierId = testData.maakCompleetDossier();
        LocalDate trouwdatum = marriageIntakeService.findByDossierId(dossierId).datumTijdHuwelijk().toLocalDate();
        LocalDate maandag = trouwdatum.minusDays(trouwdatum.getDayOfWeek().getValue() - 1);
        marriageIntakeService.dienIn(dossierId);

        assertThat(trouwlijstAdministrationService.findBevestigdeDossiers(maandag, maandag.plusDays(6))).isEmpty();

        workflow.wijsToe(List.of(new ToewijzingDto(dossierId, "123", null)));
        workflow.wijzigStatus(dossierId, DossierStatus.WACHT_OP_CEREMONIE);

        List<ListTrouwlijstDossierDto> lijst =
                trouwlijstAdministrationService.findBevestigdeDossiers(maandag, maandag.plusDays(6));
        assertThat(lijst).singleElement().satisfies(dto -> {
            assertThat(dto.dossierId()).isEqualTo(dossierId);
            assertThat(dto.datum()).isEqualTo(trouwdatum);
            assertThat(dto.partners()).hasSize(2);
            assertThat(dto.taal()).isEqualTo(CeremonieTaal.NEDERLANDS.getLabel());
            assertThat(dto.aantalBezoekers()).isEqualTo(4);
            assertThat(dto.partners()).extracting(partner -> partner.naam())
                    .containsExactlyElementsOf(marriageIntakeService.findPartnerGegevens(dossierId).stream()
                            .map(partner -> partner.voornamen() + " " + partner.achternaam())
                            .toList());
        });
        assertThat(trouwlijstAdministrationService.findBevestigdeDossiers(
                maandag.plusWeeks(1), maandag.plusWeeks(1).plusDays(6))).isEmpty();
    }

    @Test
    void vanafWachtOpCeremonieTotEnMetAkteGepasseerdWordtGetoond() {
        UUID id = testData.maakCompleetDossier();
        LocalDate datum = marriageIntakeService.findByDossierId(id).datumTijdHuwelijk().toLocalDate();
        assertThat(trouwlijstAdministrationService.findBevestigdeDossiers(datum, datum)).isEmpty();
        marriageIntakeService.dienIn(id);
        assertThat(trouwlijstAdministrationService.findBevestigdeDossiers(datum, datum)).isEmpty();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        assertThat(trouwlijstAdministrationService.findBevestigdeDossiers(datum, datum)).isEmpty();
        for (DossierStatus status : List.of(DossierStatus.IN_BEHANDELING, DossierStatus.WACHT_OP_AANVULLING,
                DossierStatus.WACHT_OP_BETALING)) {
            workflow.wijzigStatus(id, status);
            assertThat(trouwlijstAdministrationService.findBevestigdeDossiers(datum, datum)).isEmpty();
        }
        workflow.wijzigStatus(id, DossierStatus.WACHT_OP_CEREMONIE);
        assertThat(trouwlijstAdministrationService.findBevestigdeDossiers(datum, datum))
                .extracting(ListTrouwlijstDossierDto::dossierId).containsExactly(id);
        // Ook op de dag zelf, als de akte wordt of is gepasseerd, blijft de ceremonie op de lijst
        workflow.wijzigStatus(id, DossierStatus.AKTE_PASSEREN);
        assertThat(trouwlijstAdministrationService.findBevestigdeDossiers(datum, datum))
                .extracting(ListTrouwlijstDossierDto::dossierId).containsExactly(id);
        workflow.wijzigStatus(id, DossierStatus.AKTE_GEPASSEERD);
        assertThat(trouwlijstAdministrationService.findBevestigdeDossiers(datum, datum))
                .extracting(ListTrouwlijstDossierDto::dossierId).containsExactly(id);
    }

    @Test
    void exporteer_maaktExcelMetEenRijPerDossier() throws IOException {
        UUID dossierId = testData.maakCompleetDossier();
        LocalDate trouwdatum = marriageIntakeService.findByDossierId(dossierId).datumTijdHuwelijk().toLocalDate();
        LocalDate maandag = trouwdatum.minusDays(trouwdatum.getDayOfWeek().getValue() - 1);
        marriageIntakeService.dienIn(dossierId);
        workflow.wijsToe(List.of(new ToewijzingDto(dossierId, "123", null)));
        workflow.wijzigStatus(dossierId, DossierStatus.WACHT_OP_CEREMONIE);

        byte[] excel = trouwlijstAdministrationService.exporteer(maandag, maandag.plusDays(6));

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
            var sheet = workbook.getSheetAt(0);
            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).startsWith("Datum: ");
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).startsWith("Trouwlocatie: ");
            assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).isEqualTo("ABS");
            assertThat(sheet.getRow(2).getCell(10).getStringCellValue()).isEqualTo("Taal");
            assertThat(sheet.getRow(2).getCell(11).getStringCellValue()).isEqualTo("Aantal bezoekers");
            assertThat(sheet.getRow(3).getCell(3).getStringCellValue()).matches("\\d{2}:\\d{2}");
            assertThat(sheet.getRow(3).getCell(10).getStringCellValue())
                    .isEqualTo(CeremonieTaal.NEDERLANDS.getLabel());
            assertThat(sheet.getRow(3).getCell(11).getStringCellValue()).isEqualTo("4");
        }
    }

    @Test
    void lijstEnExportBevragenDeBrpNietAlsDeNaamIsVastgelegd() {
        LocalDate datum = bevestig(testData.maakCompleetDossier());
        personLookupService.setOnbereikbaar(true);

        assertThat(namen(datum)).containsExactly("Pieter Jansen", "Chavéliën Dëhlano");
        assertThat(trouwlijstAdministrationService.exporteer(datum, datum)).isNotEmpty();
    }

    @Test
    void ontbrekendeNaamKomtAlsnogUitDeBrp() {
        personLookupService.setOnbereikbaar(true);
        UUID dossierId = testData.maakCompleetDossier();
        personLookupService.setOnbereikbaar(false);
        LocalDate datum = bevestig(dossierId);

        assertThat(namen(datum)).containsExactly("Pieter Jansen", "Chavéliën Dëhlano");
    }

    @Test
    void onbekendInDeBrpToontGeenBsn() {
        BurgerServiceNummer onbekend = new BurgerServiceNummer("999990135");
        testData.maakBeschikbaarheidVoorKleinHuwelijk();
        LocalDate datum = bevestig(testData.maakCompleetDossier(BSN_PARTNER_1, onbekend));

        assertThat(namen(datum)).containsExactly("Pieter Jansen", "Onbekend");
    }

    @Test
    void aantalQuerysBlijftGelijkBijMeerDossiers() {
        LocalDate eerste = bevestig(testData.maakCompleetDossier());
        long querysBijEen = aantalQuerys(eerste, eerste.plusYears(1), 1);

        bevestig(testData.maakCompleetDossier(new BurgerServiceNummer("999990007"),
                new BurgerServiceNummer("999990019")));
        bevestig(testData.maakCompleetDossier(new BurgerServiceNummer("999990202"),
                new BurgerServiceNummer("999990123")));

        assertThat(aantalQuerys(eerste, eerste.plusYears(1), 3)).isEqualTo(querysBijEen);
    }

    /** Dient het dossier in, zet het op de trouwlijst en geeft de trouwdatum terug. */
    private LocalDate bevestig(UUID dossierId) {
        marriageIntakeService.dienIn(dossierId);
        workflow.wijsToe(List.of(new ToewijzingDto(dossierId, "123", null)));
        workflow.wijzigStatus(dossierId, DossierStatus.WACHT_OP_CEREMONIE);
        return marriageIntakeService.findByDossierId(dossierId).datumTijdHuwelijk().toLocalDate();
    }

    private List<String> namen(LocalDate datum) {
        return trouwlijstAdministrationService.findBevestigdeDossiers(datum, datum).stream()
                .flatMap(dossier -> dossier.partners().stream())
                .map(partner -> partner.naam())
                .toList();
    }

    private long aantalQuerys(LocalDate van, LocalDate tot, int verwachtAantalDossiers) {
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            assertThat(trouwlijstAdministrationService.findBevestigdeDossiers(van, tot))
                    .hasSize(verwachtAantalDossiers);
            return statistics.getPrepareStatementCount();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }
}
