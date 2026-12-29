package nl.rotterdam.verbonden.core.features.dossier_import.application;

import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.OnlineBetalenService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingLooptAlException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.IndienenZonderBetalingNietMogelijkException;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierWorkflowService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BehandelaarFilter;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ToewijzingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.WorkflowDto;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.DossierImportResultaat;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.ImportRijResultaat;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.ImportRijResultaat.Uitkomst;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TijdslotNietBeschikbaarException;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.TestOnlineBetaalService;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFFormulaEvaluator;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class DossierImportIntegrationTest {

    private static final String VOORBEELD = "VOORBEELD-0001";
    private static final String DOSSIERNUMMER = "IMPORT-0001";

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private OnlineBetalenService onlineBetalenService;

    @Autowired
    private DossierImportService dossierImportService;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private DossierWorkflowService dossierWorkflowService;

    @Autowired
    private CompleetDossierTestData testData;

    @Autowired
    private InstelbareKlok klok;

    @Autowired
    private TestOnlineBetaalService betaalprovider;

    /** De klok en de betaalprovider worden gedeeld met andere testklassen en draaien niet mee terug met de transactie. */
    @AfterEach
    void zetTerug() {
        klok.zetTerug();
        betaalprovider.reset();
    }

    /** Met een eigen dossiernummer is de voorbeeldrij een goed dossier: het voorbeeld klopt. */
    @Test
    void voorbeeldrijMetEenEigenDossiernummer_komtZonderFoutenDoorDeControle() {
        DossierImportResultaat resultaat = dossierImportService.controleer(template());

        assertThat(resultaat.heeftFouten()).isFalse();
        assertThat(resultaat.geimporteerd()).isFalse();
        assertThat(resultaat.rijen()).singleElement().satisfies(rij -> {
            assertThat(rij.rij()).isEqualTo(2);
            assertThat(rij.dossiernummer()).isEqualTo(DOSSIERNUMMER);
            assertThat(rij.uitkomst()).isEqualTo(Uitkomst.NIEUW);
        });
        assertThat(zoek(DOSSIERNUMMER, null)).isEmpty();
    }

    @Test
    void templateMetAlleenDeVoorbeeldrij_importeertNiets() {
        byte[] template = dossierImportService.maakTemplate();

        DossierImportResultaat controle = dossierImportService.controleer(template);
        DossierImportResultaat resultaat = dossierImportService.importeer(template);

        assertThat(controle.rijen()).singleElement().satisfies(rij -> {
            assertThat(rij.rij()).isEqualTo(2);
            assertThat(rij.dossiernummer()).isEqualTo(VOORBEELD);
            assertThat(rij.uitkomst()).isEqualTo(Uitkomst.VOORBEELDRIJ);
            assertThat(rij.dossierId()).isNull();
        });
        assertThat(controle.heeftFouten()).isFalse();
        assertThat(controle.aantal(Uitkomst.NIEUW)).isZero();
        assertThat(resultaat.rijen()).extracting(ImportRijResultaat::uitkomst).containsExactly(Uitkomst.VOORBEELDRIJ);
        assertThat(resultaat.aantal(Uitkomst.NIEUW)).isZero();
        assertThat(zoek(VOORBEELD, null)).isEmpty();
    }

    /** De voorbeeldrij herkent Verbonden aan het dossiernummer, ook met kleine letters of spaties eromheen. */
    @Test
    void voorbeeldrijBovenEchteRijen_wordtOvergeslagenEnDeEchteRijenWordenGeimporteerd() {
        byte[] bestand = wijzig(dossierImportService.maakTemplate(), dossiers -> {
            kopieerRij(dossiers, 1, 2);
            kopieerRij(dossiers, 1, 3);
            zetInRij(dossiers, 2, "Dossiernummer", DOSSIERNUMMER);
            zetInRij(dossiers, 3, "Dossiernummer", " voorbeeld-0001 ");
        });

        DossierImportResultaat resultaat = dossierImportService.importeer(bestand);

        assertThat(resultaat.geimporteerd()).isTrue();
        assertThat(resultaat.rijen()).extracting(ImportRijResultaat::uitkomst)
                .containsExactly(Uitkomst.VOORBEELDRIJ, Uitkomst.NIEUW, Uitkomst.VOORBEELDRIJ);
        assertThat(zoek(DOSSIERNUMMER, AanmaakKanaal.IMPORT)).singleElement()
                .satisfies(dto -> assertThat(dto.dossierId()).isEqualTo(resultaat.rijen().get(1).dossierId()));
        assertThat(zoek(VOORBEELD, null)).isEmpty();
    }

    @Test
    void importeer_slaatHetDossierOpMetPartnersGetuigenAfspraakEnNotitie() {
        DossierImportResultaat resultaat = dossierImportService.importeer(template());

        assertThat(resultaat.geimporteerd()).isTrue();
        ImportRijResultaat rij = resultaat.rijen().getFirst();
        DossierDetailDto dossier = dossierAdministrationService.findDetail(rij.dossierId());
        assertThat(dossier.dossiernummer()).isEqualTo(DOSSIERNUMMER);
        assertThat(dossier.kanaal()).isEqualTo(AanmaakKanaal.IMPORT);
        assertThat(dossier.aangemaaktDoor()).isEqualTo("medewerker");
        assertThat(dossier.status()).isEqualTo(DossierStatus.INGEDIEND);
        WorkflowDto workflow = dossierWorkflowService.findWorkflow(rij.dossierId());
        assertThat(workflow.behandelaar()).isNull();
        assertThat(workflow.historie()).singleElement().satisfies(historie -> {
            assertThat(historie.status()).isEqualTo(DossierStatus.INGEDIEND);
            assertThat(historie.medewerker()).isEqualTo("medewerker");
        });
        assertThat(dossier.aangemaaktOp()).isEqualTo(LocalDateTime.of(2026, 11, 2, 10, 15));
        assertThat(dossier.ingediendOp()).isEqualTo(LocalDateTime.of(2026, 11, 3, 9, 30));
        assertThat(dossier.datumTijdHuwelijk()).isEqualTo(LocalDateTime.of(2027, 6, 18, 11, 0));
        assertThat(dossier.partners()).extracting(partner -> partner.gegevens().bsn())
                .containsExactly(new BurgerServiceNummer("999999540"), new BurgerServiceNummer("999999527"));
        assertThat(dossier.partners()).allSatisfy(partner ->
                assertThat(partner.identiteitGecontroleerdDoor()).isNull());
        assertThat(dossier.getuigen()).extracting(DetailGetuigeDto::naam)
                .containsExactly("Piet de Vries", "Anna Bakker");
        assertThat(dossier.extraKeuzes().ringenUitwisselen()).isTrue();
        assertThat(dossierAdministrationService.findNotities(rij.dossierId()))
                .extracting(ListDossierNotitieDto::tekst)
                .containsExactly("(Geïmporteerd via bulk-import) Paar wil graag een korte toespraak.");
        assertThat(zoek(DOSSIERNUMMER, AanmaakKanaal.IMPORT)).singleElement()
                .satisfies(dto -> assertThat(dto.dossierId()).isEqualTo(rij.dossierId()));
        assertThat(zoek(DOSSIERNUMMER, AanmaakKanaal.BALIE)).isEmpty();
    }

    @Test
    void opnieuwImporteren_slaatHetBestaandeDossierOverZonderVerschillen() {
        byte[] template = template();
        dossierImportService.importeer(template);

        DossierImportResultaat resultaat = dossierImportService.importeer(template);

        assertThat(resultaat.geimporteerd()).isTrue();
        assertThat(resultaat.rijen()).singleElement().satisfies(rij -> {
            assertThat(rij.uitkomst()).isEqualTo(Uitkomst.BESTOND_AL);
            assertThat(rij.dossierId()).isNotNull();
            assertThat(rij.meldingen()).isEmpty();
        });
        assertThat(zoek(DOSSIERNUMMER, null)).hasSize(1);
    }

    /**
     * Een getuige die op de dag van de ceremonie (18-06-2027) nog geen 18 is, houdt de import niet tegen: de
     * waarschuwing staat in het resultaat en komt als notitie bij het dossier. Precies 18 is goed.
     */
    @Test
    void getuigeJongerDan18_isEenWaarschuwingInDeNotities() {
        byte[] bestand = wijzig(template(), dossiers -> {
            zet(dossiers, "Getuige 1 geboortedatum", "18-06-2009");
            zet(dossiers, "Getuige 2 geboortedatum", "19-06-2009");
        });
        String waarschuwing = "Waarschuwing: getuige 2 (Anna Bakker) is op de dag van de ceremonie (18-06-2027) "
                + "jonger dan 18 jaar.";

        assertThat(dossierImportService.controleer(bestand).rijen()).singleElement().satisfies(rij -> {
            assertThat(rij.uitkomst()).isEqualTo(Uitkomst.NIEUW);
            assertThat(rij.meldingen()).containsExactly(waarschuwing);
        });

        DossierImportResultaat resultaat = dossierImportService.importeer(bestand);

        assertThat(resultaat.geimporteerd()).isTrue();
        ImportRijResultaat rij = resultaat.rijen().getFirst();
        assertThat(rij.meldingen()).containsExactly(waarschuwing);
        assertThat(dossierAdministrationService.findNotities(rij.dossierId()))
                .extracting(ListDossierNotitieDto::tekst)
                .containsExactlyInAnyOrder("(Geïmporteerd via bulk-import) Paar wil graag een korte toespraak.",
                        "(Geïmporteerd via bulk-import) " + waarschuwing);
        assertThat(dossierImportService.importeer(bestand).rijen()).singleElement()
                .satisfies(opnieuw -> assertThat(opnieuw.meldingen()).isEmpty());
    }

    @Test
    void gewijzigdeRij_noemtDeKolommenDieVerschillenEnWijzigtNiets() {
        byte[] template = template();
        DossierImportResultaat eerste = dossierImportService.importeer(template);

        byte[] gewijzigd = wijzig(template, dossiers -> {
            zet(dossiers, "Getuige 1 volledige naam", "Petra de Vries");
            zet(dossiers, "Datum en tijd ceremonie", "18-06-2027 14:00");
            zet(dossiers, "Notitie 2", "Nieuwe notitie");
        });
        DossierImportResultaat resultaat = dossierImportService.controleer(gewijzigd);

        assertThat(resultaat.rijen()).singleElement().satisfies(rij -> {
            assertThat(rij.uitkomst()).isEqualTo(Uitkomst.BESTOND_AL);
            assertThat(rij.meldingen()).containsExactly(
                    "Verschilt in: Datum en tijd ceremonie, Getuige 1 volledige naam, Notitie 2");
        });
        DossierDetailDto dossier = dossierAdministrationService.findDetail(eerste.rijen().getFirst().dossierId());
        assertThat(dossier.getuigen().getFirst().naam()).isEqualTo("Piet de Vries");
    }

    @Test
    void dossierInBehandeling_krijgtDeBehandelaarUitHetBestand() {
        byte[] bestand = wijzig(template(), dossiers -> {
            zet(dossiers, "Status", "In behandeling");
            zet(dossiers, "Behandelaar", "j.jansen");
        });

        DossierImportResultaat resultaat = dossierImportService.importeer(bestand);

        assertThat(resultaat.geimporteerd()).isTrue();
        UUID dossierId = resultaat.rijen().getFirst().dossierId();
        WorkflowDto workflow = dossierWorkflowService.findWorkflow(dossierId);
        assertThat(workflow.status()).isEqualTo(DossierStatus.IN_BEHANDELING);
        assertThat(workflow.behandelaar()).isEqualTo("j.jansen");
        assertThat(workflow.historie()).singleElement().satisfies(historie -> {
            assertThat(historie.status()).isEqualTo(DossierStatus.IN_BEHANDELING);
            assertThat(historie.behandelaar()).as("de historie bewaart de behandelaar uit het bestand")
                    .isEqualTo("j.jansen");
        });
        assertThat(dossierWorkflowService.search(DOSSIERNUMMER, AanmaakKanaal.IMPORT, BehandelaarFilter.SPECIFIEK,
                "j.jansen", PageRequest.of(0, 10)))
                .extracting(ListDossierDto::dossierId).containsExactly(dossierId);

        assertThat(dossierImportService.controleer(bestand).rijen()).singleElement()
                .satisfies(rij -> assertThat(rij.meldingen()).isEmpty());
        byte[] andereBehandelaar = wijzig(bestand, dossiers -> zet(dossiers, "Behandelaar", "p.pietersen"));
        assertThat(dossierImportService.controleer(andereBehandelaar).rijen()).singleElement()
                .satisfies(rij -> assertThat(rij.meldingen()).containsExactly("Verschilt in: Behandelaar"));
    }

    @ParameterizedTest
    @EnumSource(DossierStatus.class)
    void elkeStatus_isTeImporterenEnDaarnaInBeheerVerderTeBehandelen(DossierStatus status) {
        boolean metBehandelaar = status.isActief() && status.kanToewijzen() && status != DossierStatus.INGEDIEND;
        byte[] bestand = wijzig(template(), dossiers -> {
            zet(dossiers, "Status", status.getLabel());
            if (metBehandelaar) {
                zet(dossiers, "Behandelaar", "j.jansen");
            }
        });

        DossierImportResultaat resultaat = dossierImportService.importeer(bestand);

        assertThat(resultaat.rijen()).singleElement()
                .satisfies(rij -> assertThat(rij.uitkomst()).as("%s", rij.meldingen()).isEqualTo(Uitkomst.NIEUW));
        UUID id = resultaat.rijen().getFirst().dossierId();
        WorkflowDto workflow = dossierWorkflowService.findWorkflow(id);
        assertThat(workflow.status()).isEqualTo(status);
        assertThat(workflow.behandelaar()).isEqualTo(metBehandelaar ? "j.jansen" : null);
        assertThat(dossierImportService.controleer(bestand).rijen()).singleElement()
                .satisfies(rij -> assertThat(rij.meldingen()).isEmpty());
        assertThat(dossierAdministrationService.findDetail(id)).isNotNull();
        if (status.isActief() && status.kanToewijzen()) {
            dossierWorkflowService.wijsToe(List.of(new ToewijzingDto(id, "p.pietersen", workflow.behandelaar())));
            assertThat(dossierWorkflowService.findWorkflow(id).status()).isEqualTo(DossierStatus.TOEGEWEZEN);
        }
    }

    @Test
    void behandelaar_isVerplichtBijEenToegewezenDossierEnKanNietVoorHetToewijzen() {
        byte[] bestand = wijzig(template(), dossiers -> {
            kopieerRij(dossiers, 1, 2);
            zetInRij(dossiers, 1, "Status", "TOEGEWEZEN");
            zetInRij(dossiers, 2, "Dossiernummer", "IMPORT-0002");
            zetInRij(dossiers, 2, "Behandelaar", "j.jansen");
        });

        DossierImportResultaat resultaat = dossierImportService.controleer(bestand);

        assertThat(resultaat.rijen()).extracting(ImportRijResultaat::meldingen).containsExactly(
                List.of("Behandelaar: is verplicht bij status Toegewezen"),
                List.of("Behandelaar: kan niet bij status Ingediend: het dossier is nog niet toegewezen"));
    }

    @ParameterizedTest
    @EnumSource(value = DossierStatus.class, names = {"CONCEPT", "GEANNULEERD"}, mode = EnumSource.Mode.EXCLUDE)
    void ingediendOp_isVerplichtVanafIngediend(DossierStatus status) {
        byte[] bestand = metStatus(status, "");

        assertThat(dossierImportService.controleer(bestand).rijen()).singleElement()
                .satisfies(rij -> assertThat(rij.meldingen())
                        .containsExactly("Ingediend op: is verplicht bij status " + status.getLabel()));
    }

    @ParameterizedTest
    @EnumSource(value = DossierStatus.class, names = {"CONCEPT", "GEANNULEERD"})
    void ingediendOp_magOntbrekenBijConceptEnGeannuleerd(DossierStatus status) {
        byte[] bestand = metStatus(status, "");

        assertThat(dossierImportService.controleer(bestand).rijen()).singleElement()
                .satisfies(rij -> assertThat(rij.meldingen()).isEmpty());
    }

    /** De voorbeeldrij met deze status, een behandelaar als die verplicht is, en deze waarde bij Ingediend op. */
    private byte[] metStatus(DossierStatus status, String ingediendOp) {
        boolean metBehandelaar = status.isActief() && status.kanToewijzen() && status != DossierStatus.INGEDIEND;
        return wijzig(template(), dossiers -> {
            zet(dossiers, "Status", status.name());
            zet(dossiers, "Ingediend op", ingediendOp);
            if (metBehandelaar) {
                zet(dossiers, "Behandelaar", "j.jansen");
            }
        });
    }

    @Test
    void afgerondDossier_magZonderBehandelaar() {
        byte[] bestand = wijzig(template(), dossiers ->
                zet(dossiers, "Status", "AKTE_GEPASSEERD"));

        DossierImportResultaat resultaat = dossierImportService.importeer(bestand);

        assertThat(resultaat.geimporteerd()).isTrue();
        WorkflowDto workflow = dossierWorkflowService.findWorkflow(resultaat.rijen().getFirst().dossierId());
        assertThat(workflow.status()).isEqualTo(DossierStatus.AKTE_GEPASSEERD);
        assertThat(workflow.behandelaar()).isNull();
    }

    @Test
    void foutenInEenRij_wordenPerKolomGemeldEnNietsWordtOpgeslagen() {
        byte[] bestand = wijzig(template(), dossiers -> {
            zet(dossiers, "Registratietype", "SAMENWONEN");
            zet(dossiers, "Partner 1 BSN", "123");
            zet(dossiers, "Datum en tijd ceremonie", "31-02-2027 10:00");
            zet(dossiers, "Getuige 2 volledige naam", null);
            zet(dossiers, "Getuige 2 woonplaats", "Delft");
        });

        DossierImportResultaat resultaat = dossierImportService.importeer(bestand);

        assertThat(resultaat.geimporteerd()).isFalse();
        assertThat(resultaat.rijen()).singleElement().satisfies(rij -> {
            assertThat(rij.uitkomst()).isEqualTo(Uitkomst.FOUT);
            assertThat(rij.meldingen()).containsExactlyInAnyOrder(
                    "Registratietype: 'SAMENWONEN' staat niet in de keuzelijst Registratietype",
                    "Partner 1 BSN: '123' is geen geldig BSN",
                    "Datum en tijd ceremonie: '31-02-2027 10:00' is geen datum en tijd "
                            + "(dd-mm-jjjj uu:mm, of jjjj-mm-dd uu:mm:ss +01:00)",
                    "Getuige 2 volledige naam: is verplicht als er iets van deze getuige is ingevuld");
        });
        assertThat(zoek(DOSSIERNUMMER, null)).isEmpty();
    }

    @Test
    void eenFouteRij_houdtDeGoedeRijenOokTegen() {
        byte[] bestand = wijzig(template(), dossiers -> {
            kopieerRij(dossiers, 1, 2);
            zetInRij(dossiers, 2, "Dossiernummer", "IMPORT-0002");
            zetInRij(dossiers, 2, "Status", null);
        });

        DossierImportResultaat resultaat = dossierImportService.importeer(bestand);

        assertThat(resultaat.geimporteerd()).isFalse();
        assertThat(resultaat.rijen()).extracting(ImportRijResultaat::uitkomst)
                .containsExactly(Uitkomst.NIEUW, Uitkomst.FOUT);
        assertThat(resultaat.rijen().get(1).meldingen()).containsExactly("Status: is verplicht");
        assertThat(zoek(DOSSIERNUMMER, null)).isEmpty();
    }

    @Test
    void hetzelfdeDossiernummerTweeKeerInHetBestand_isEenFout() {
        byte[] bestand = wijzig(template(), dossiers -> kopieerRij(dossiers, 1, 2));

        DossierImportResultaat resultaat = dossierImportService.controleer(bestand);

        assertThat(resultaat.rijen()).extracting(ImportRijResultaat::uitkomst)
                .containsExactly(Uitkomst.NIEUW, Uitkomst.FOUT);
        assertThat(resultaat.rijen().get(1).meldingen()).containsExactly("Dossiernummer: komt ook voor in rij 2");
    }

    /**
     * Datum-tijden zoals een database ze exporteert. Met een tijdzone worden ze omgerekend naar Nederlandse tijd, met
     * zomer- en wintertijd; zonder tijdzone zijn ze al Nederlandse tijd.
     */
    @Test
    void datumTijdMetTijdzone_wordtOmgerekendNaarNederlandseTijd() {
        byte[] bestand = wijzig(template(), dossiers -> {
            zet(dossiers, "Aangemaakt op", "2026-10-26 11:20:00.0000000 +01:00");
            zet(dossiers, "Ingediend op", "2026-11-03 09:30:00.0000000");
            zet(dossiers, "Datum en tijd ceremonie", "2027-06-18T09:00:00Z");
        });

        DossierImportResultaat resultaat = dossierImportService.importeer(bestand);

        assertThat(resultaat.geimporteerd()).isTrue();
        DossierDetailDto dossier = dossierAdministrationService.findDetail(resultaat.rijen().getFirst().dossierId());
        assertThat(dossier.aangemaaktOp()).isEqualTo(LocalDateTime.of(2026, 10, 26, 11, 20));
        assertThat(dossier.ingediendOp()).isEqualTo(LocalDateTime.of(2026, 11, 3, 9, 30));
        assertThat(dossier.datumTijdHuwelijk()).isEqualTo(LocalDateTime.of(2027, 6, 18, 11, 0));
    }

    @Test
    void ongeldigeDatumMetTijdzone_isEenFout() {
        byte[] bestand = wijzig(template(),
                dossiers -> zet(dossiers, "Aangemaakt op", "2026-02-30 11:20:00 +01:00"));

        assertThat(dossierImportService.controleer(bestand).rijen()).singleElement()
                .satisfies(rij -> assertThat(rij.meldingen()).containsExactly("Aangemaakt op: '2026-02-30 11:20:00 "
                        + "+01:00' is geen datum en tijd (dd-mm-jjjj uu:mm, of jjjj-mm-dd uu:mm:ss +01:00)"));
    }

    @Test
    void formulesNaarEenAnderTabbladEnAfwijkendGeschrevenKoppen_werken() {
        byte[] bestand = wijzig(template(), dossiers -> {
            Sheet bron = dossiers.getWorkbook().createSheet("Bron");
            Row bronrij = bron.createRow(0);
            bronrij.createCell(0).setCellValue("ZAAK-77");
            bronrij.createCell(1).setCellValue("P");
            formule(dossiers, "Dossiernummer", "Bron!A1");
            formule(dossiers, "Registratietype", "IF(Bron!B1=\"H\",\"HUWELIJK\",\"GEREGISTREERD_PARTNERSCHAP\")");
            zet(dossiers, "Internationale akte", "Nee");
            hernoemKop(dossiers, "Notitie 1", "NOTITIE_1");
            XSSFFormulaEvaluator.evaluateAllFormulaCells((XSSFWorkbook) dossiers.getWorkbook());
        });

        DossierImportResultaat resultaat = dossierImportService.importeer(bestand);

        assertThat(resultaat.geimporteerd()).isTrue();
        DossierDetailDto dossier = dossierAdministrationService.findDetail(resultaat.rijen().getFirst().dossierId());
        assertThat(dossier.dossiernummer()).isEqualTo("ZAAK-77");
        assertThat(dossier.registratieType().name()).isEqualTo("GEREGISTREERD_PARTNERSCHAP");
        assertThat(dossierAdministrationService.findNotities(dossier.dossierId())).hasSize(1);
    }

    @Test
    void ontbrekendeVerplichteKolom_isEenFoutInHetBestand() {
        byte[] bestand = wijzig(template(),
                dossiers -> hernoemKop(dossiers, "Status", "Stand"));

        DossierImportResultaat resultaat = dossierImportService.controleer(bestand);

        assertThat(resultaat.bestandsfouten()).containsExactly("De verplichte kolom 'Status' ontbreekt in rij 1.");
        assertThat(resultaat.rijen()).isEmpty();
    }

    @Test
    void geenExcelBestand_isEenFoutInHetBestand() {
        DossierImportResultaat resultaat =
                dossierImportService.controleer("geen excel".getBytes(StandardCharsets.UTF_8));

        assertThat(resultaat.bestandsfouten())
                .containsExactly("Het bestand kan niet worden gelezen. Is het een Excel-bestand (.xlsx)?");
    }

    @Test
    void template_heeftUitlegEnKeuzelijstenMetWaardenUitBeheer() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(dossierImportService.maakTemplate()))) {
            assertThat(workbook.getSheet("Uitleg")).isNotNull();
            Sheet keuzelijsten = workbook.getSheet("Keuzelijsten");
            assertThat(keuzelijsten.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Registratietype");
            assertThat(keuzelijsten.getRow(1).getCell(0).getStringCellValue()).isEqualTo("HUWELIJK");
            assertThat(workbook.getName("lijst_Locatie").getRefersToFormula()).startsWith("OFFSET(Keuzelijsten!");
            assertThat(workbook.getSheet("Dossiers").getDataValidations())
                    .extracting(validatie -> validatie.getValidationConstraint().getFormula1())
                    .contains("lijst_Taal", "lijst_Huwelijkstype", "lijst_JaNee");
        }
    }

    /** Een geïmporteerd dossier geldt als betaald: het concept kost geld, maar kan zonder betaling worden ingediend. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void geimporteerdConcept_kanZonderBetalingWordenIngediendMetOfZonderBevestigingsmail(boolean bevestigingsmail) {
        UUID dossierId = importeerCompleetConcept();
        assertThat(dossierAdministrationService.findDetail(dossierId).totaalPrijs().isPositive()).isTrue();
        assertThatThrownBy(() -> dossierAdministrationService.dienIn(dossierId))
                .isInstanceOf(IndienenZonderBetalingNietMogelijkException.class);

        dossierAdministrationService.dienImportIn(dossierId, bevestigingsmail);

        assertThat(dossierAdministrationService.findDetail(dossierId).status()).isEqualTo(DossierStatus.INGEDIEND);
        assertThat(dossierAdministrationService.findMails(dossierId).isEmpty()).isEqualTo(!bevestigingsmail);
    }

    @Test
    void geimporteerdConcept_kanNietWordenIngediendTijdensEenOnlineBetaling() {
        UUID dossierId = importeerCompleetConcept();
        onlineBetalenService.startBetaling(dossierId, new BurgerServiceNummer("999999540"),
                "https://verbonden.test/retour");

        assertThatThrownBy(() -> dossierAdministrationService.dienImportIn(dossierId, true))
                .isInstanceOf(BetalingLooptAlException.class);
    }

    /** De afspraak is in het andere systeem gemaakt en hoeft niet op de tijdsloten van Verbonden te passen. */
    @Test
    void geimporteerdConcept_metTijdBuitenDeTijdsloten_kanOnlineWordenBetaald() {
        UUID dossierId = importeerCompleetConcept();
        LocalDateTime ceremonie = marriageIntakeService.findDatumTijdHuwelijk(dossierId);
        assertThat(marriageIntakeService.findAllBeschikbareSlots(dossierId)).doesNotContain(ceremonie);

        assertThat(marriageIntakeService.isTijdslotVervallen(dossierId)).isFalse();
        onlineBetalenService.startBetaling(dossierId, new BurgerServiceNummer("999999540"),
                "https://verbonden.test/retour");
    }

    /** De import controleert het tijdslot niet, dus een geïmporteerd dossier kan op het tijdslot van een concept staan. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void tijdslotVanEenConceptBezetDoorGeimporteerdDossier_paarKanNietIndienenOfBetalen(boolean kostGeld) {
        klok.zetOp(LocalDate.of(2026, 12, 15));
        UUID dossierId = kostGeld ? testData.maakCompleetBetaaldDossier() : testData.maakCompleetDossier();
        importeerOpHetTijdslotVan(dossierId, DossierStatus.INGEDIEND);

        assertThat(marriageIntakeService.isTijdslotVervallen(dossierId)).isTrue();
        assertThatThrownBy(() -> startBetaling(dossierId)).isInstanceOf(TijdslotNietBeschikbaarException.class);

        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.CONCEPT);
        assertThat(onlineBetalenService.findLaatsteBetaling(dossierId)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void geannuleerdDossierOpHetzelfdeTijdslot_blokkeertIndienenEnBetalenNiet(boolean kostGeld) {
        klok.zetOp(LocalDate.of(2026, 12, 15));
        UUID dossierId = kostGeld ? testData.maakCompleetBetaaldDossier() : testData.maakCompleetDossier();
        importeerOpHetTijdslotVan(dossierId, DossierStatus.GEANNULEERD);

        assertThat(marriageIntakeService.isTijdslotVervallen(dossierId)).isFalse();
        startBetaling(dossierId);

        assertThat(marriageIntakeService.findStatus(dossierId))
                .isEqualTo(kostGeld ? DossierStatus.CONCEPT : DossierStatus.INGEDIEND);
        assertThat(onlineBetalenService.findLaatsteBetaling(dossierId).isPresent()).isEqualTo(kostGeld);
    }

    private void startBetaling(UUID dossierId) {
        onlineBetalenService.startBetaling(dossierId, CompleetDossierTestData.BSN_PARTNER_1,
                "https://verbonden.test/retour");
    }

    private void importeerOpHetTijdslotVan(UUID dossierId, DossierStatus status) {
        var dossier = marriageIntakeService.findByDossierId(dossierId);
        byte[] bestand = wijzig(template(), dossiers -> {
            zet(dossiers, "Status", status.name());
            zet(dossiers, "Locatie", dossier.huwelijksLocatie());
            zet(dossiers, "Datum en tijd ceremonie", dossier.datumTijdHuwelijk()
                    .format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm")));
        });
        UUID geimporteerd = dossierImportService.importeer(bestand).rijen().getFirst().dossierId();
        assertThat(marriageIntakeService.findStatus(geimporteerd)).isEqualTo(status);
        assertThat(marriageIntakeService.findDatumTijdHuwelijk(geimporteerd)).isEqualTo(dossier.datumTijdHuwelijk());
        assertThat(marriageIntakeService.findByDossierId(geimporteerd).huwelijksLocatie())
                .isEqualTo(dossier.huwelijksLocatie());
    }

    private UUID importeerCompleetConcept() {
        byte[] bestand = wijzig(template(), dossiers -> {
            zet(dossiers, "Status", "CONCEPT");
            zet(dossiers, "Ingediend op", null);
            zet(dossiers, "Internationale akte", "Ja");
        });
        DossierImportResultaat resultaat = dossierImportService.importeer(bestand);
        assertThat(resultaat.rijen().getFirst().meldingen()).isEmpty();
        UUID dossierId = resultaat.rijen().getFirst().dossierId();
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 1, "Jansen");
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 2, "Jansen");
        assertThat(dossierAdministrationService.findDetail(dossierId).ontbrekendeOnderdelen()).isEmpty();
        return dossierId;
    }

    /** De template met een eigen dossiernummer in rij 2, zodat de voorbeeldrij als echt dossier telt. */
    private byte[] template() {
        return wijzig(dossierImportService.maakTemplate(), dossiers -> zet(dossiers, "Dossiernummer", DOSSIERNUMMER));
    }

    private List<ListDossierDto> zoek(String zoekterm, AanmaakKanaal kanaal) {
        return dossierAdministrationService.search(zoekterm, kanaal, PageRequest.of(0, 10));
    }

    private static byte[] wijzig(byte[] xlsx, Consumer<Sheet> wijziging) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx));
             ByteArrayOutputStream uit = new ByteArrayOutputStream()) {
            wijziging.accept(workbook.getSheet("Dossiers"));
            workbook.write(uit);
            return uit.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void zet(Sheet dossiers, String kop, String waarde) {
        zetInRij(dossiers, 1, kop, waarde);
    }

    private static void zetInRij(Sheet dossiers, int rij, String kop, String waarde) {
        Row row = dossiers.getRow(rij);
        int kolom = kolom(dossiers, kop);
        if (waarde == null) {
            Cell cel = row.getCell(kolom);
            if (cel != null) {
                row.removeCell(cel);
            }
        } else {
            row.createCell(kolom).setCellValue(waarde);
        }
    }

    private static void formule(Sheet dossiers, String kop, String formule) {
        dossiers.getRow(1).createCell(kolom(dossiers, kop)).setCellFormula(formule);
    }

    private static void hernoemKop(Sheet dossiers, String kop, String nieuweKop) {
        dossiers.getRow(0).getCell(kolom(dossiers, kop)).setCellValue(nieuweKop);
    }

    private static void kopieerRij(Sheet dossiers, int van, int naar) {
        Row bron = dossiers.getRow(van);
        Row doel = dossiers.createRow(naar);
        for (Cell cel : bron) {
            Cell kopie = doel.createCell(cel.getColumnIndex());
            kopie.setCellStyle(cel.getCellStyle());
            switch (cel.getCellType()) {
                case NUMERIC -> kopie.setCellValue(cel.getNumericCellValue());
                case BOOLEAN -> kopie.setCellValue(cel.getBooleanCellValue());
                default -> kopie.setCellValue(cel.getStringCellValue());
            }
        }
    }

    private static int kolom(Sheet dossiers, String kop) {
        for (Cell cel : dossiers.getRow(0)) {
            if (cel.getStringCellValue().equals(kop)) {
                return cel.getColumnIndex();
            }
        }
        throw new IllegalArgumentException("Geen kolom " + kop);
    }
}
