package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.OntbrekendOnderdeel;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietWijzigbaarException;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierNietCompleetException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerToevoegenNietMogelijkException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreatePartnerDto;
import nl.rotterdam.verbonden.core.domain.BuitenlandsPersoonsnummer;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Postcode;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BestandNietToegestaanException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeExtrasDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangePartnerDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateBalieDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBijlageType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierNotitieDto;
import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailPartnerDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierBestandType;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.InzageActie;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerHeeftAlDossierException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PartnerNietInBrpException;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.PersoonsgegevensDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.repository.DossierInzageRepository;
import nl.rotterdam.verbonden.core.features.location_administration.domain.ListLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveVrijeTrouwlocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierAccessOutcome;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class DossierBeheerIntegrationTest {

    private static final BurgerServiceNummer BSN_PARTNER_1 = new BurgerServiceNummer("999990007");
    private static final BurgerServiceNummer BSN_PARTNER_2 = new BurgerServiceNummer("999990019");
    private static final BurgerServiceNummer BSN_NIET_IN_BRP = new BurgerServiceNummer("999990056");
    private static final BuitenlandsPersoonsnummer PERSOONSNUMMER = new BuitenlandsPersoonsnummer("123-45-6789");
    private static final PersoonsgegevensDto PERSOONSGEGEVENS = new PersoonsgegevensDto(
            "Smith", "John", LocalDate.of(1990, 4, 1), "Boston", "Amerikaanse", "Ongehuwd");

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private LocationAdministrationService locationAdministrationService;

    @Autowired
    private DossierInzageRepository dossierInzageRepository;

    @Autowired
    private CompleetDossierTestData testData;

    @Test
    void create_metTweeBsns_koppeltBeidePartnersEnLegtIdentiteitscontroleVast() {
        UUID dossierId = dossierAdministrationService.create(new CreateBalieDossierDto(AanmaakKanaal.BALIE,
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), BSN_PARTNER_1, BSN_PARTNER_2,
                null, null, null, null, CeremonieTaal.NEDERLANDS, 4));

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.kanaal()).isEqualTo(AanmaakKanaal.BALIE);
        assertThat(detail.aangemaaktDoor()).isEqualTo("medewerker");
        assertThat(detail.status()).isEqualTo(DossierStatus.CONCEPT);
        assertThat(detail.locatieNaam()).isNotNull();
        assertThat(detail.taal()).isEqualTo(CeremonieTaal.NEDERLANDS);
        assertThat(detail.aantalBezoekers()).isEqualTo(4);
        assertThat(detail.partners()).hasSize(2).allSatisfy(partner -> {
            assertThat(partner.identiteitGecontroleerdDoor()).isEqualTo("medewerker");
            assertThat(partner.identiteitGecontroleerdOp()).isNotNull();
        });
        assertThat(detail.partners()).extracting(p -> p.gegevens().achternaam())
                .containsExactly("Van Muiswinkel", "De Vries");

        // Beide partners kunnen zelf met DigiD verder, zonder uitnodiging
        assertThat(marriageIntakeService.resolveAccess(dossierId, BSN_PARTNER_2).scenario())
                .isEqualTo(DossierAccessOutcome.Scenario.GRANTED);
    }

    @Test
    void create_zonderCeremonietaalWordtGeweigerd() {
        assertThatThrownBy(() -> dossierAdministrationService.create(new CreateBalieDossierDto(AanmaakKanaal.BALIE,
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), BSN_PARTNER_1, BSN_PARTNER_2,
                null, null, null, null, null, 4)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("taal");
    }

    @Test
    void vrijeLocatieVanBalieDossierWordtGetoondEnKanWordenGoedgekeurd() {
        long vrijeLocatieId = locationAdministrationService.findAllLocaties().stream()
                .filter(ListLocatieDto::vrijeLocatie)
                .findFirst().orElseThrow().id();
        UUID dossierId = dossierAdministrationService.create(new CreateBalieDossierDto(AanmaakKanaal.BALIE,
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT), BSN_PARTNER_1, BSN_PARTNER_2, null, null,
                vrijeLocatieId, new SaveVrijeTrouwlocatieDto("Tuinzaal", "Straat 1, Rotterdam",
                        new Telefoonnummer("0101234567"), "Medewerker"), CeremonieTaal.NEDERLANDS, 6));

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.locatieNaam()).isEqualTo("Tuinzaal");
        assertThat(detail.vrijeTrouwlocatie()).isNotNull();
        assertThat(detail.vrijeTrouwlocatie().adres()).isEqualTo("Straat 1, Rotterdam");
        assertThat(detail.vrijeTrouwlocatie().goedgekeurd()).isFalse();

        dossierAdministrationService.keurVrijeTrouwlocatieGoed(dossierId);
        assertThat(dossierAdministrationService.findDetail(dossierId).vrijeTrouwlocatie().goedgekeurd()).isTrue();
    }

    @Test
    void updateCeremonie_wijzigtGekozenLocatieEnVrijeLocatiegegevens() {
        long vrijeLocatieId = locationAdministrationService.findAllLocaties().stream()
                .filter(ListLocatieDto::vrijeLocatie)
                .findFirst().orElseThrow().id();
        UUID dossierId = dossierAdministrationService.create(new CreateBalieDossierDto(AanmaakKanaal.BALIE,
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT), BSN_PARTNER_1, BSN_PARTNER_2, null, null,
                vrijeLocatieId, new SaveVrijeTrouwlocatieDto("Tuinzaal", "Straat 1, Rotterdam",
                        new Telefoonnummer("0101234567"), "Medewerker"), CeremonieTaal.NEDERLANDS, 6));
        dossierAdministrationService.keurVrijeTrouwlocatieGoed(dossierId);

        dossierAdministrationService.updateCeremonie(dossierId, new ChangeCeremonieDto(
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT), CeremonieTaal.ENGELS, 8, vrijeLocatieId,
                new SaveVrijeTrouwlocatieDto("Serre", "Straat 2, Rotterdam",
                        new Telefoonnummer("0107654321"), "Contactpersoon")));

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.taal()).isEqualTo(CeremonieTaal.ENGELS);
        assertThat(detail.aantalBezoekers()).isEqualTo(8);
        assertThat(detail.vrijeTrouwlocatie()).satisfies(locatie -> {
            assertThat(locatie.naam()).isEqualTo("Serre");
            assertThat(locatie.adres()).isEqualTo("Straat 2, Rotterdam");
            assertThat(locatie.telefoonnummer()).isEqualTo(new Telefoonnummer("0107654321"));
            assertThat(locatie.contactpersoon()).isEqualTo("Contactpersoon");
            assertThat(locatie.goedgekeurd()).isFalse();
        });
    }

    @Test
    void create_partnerZonderBsn_gebruiktIngevoerdePersoonsgegevens() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();

        PartnerGegevensDto partner2 = partner(dossierId, 2);
        assertThat(partner2.bsn()).isNull();
        assertThat(partner2.buitenlandsPersoonsnummer()).isEqualTo(PERSOONSNUMMER);
        assertThat(partner2.achternaam()).isEqualTo("Smith");
        assertThat(partner2.geboortedatum()).isEqualTo(LocalDate.of(1990, 4, 1));

        // Partner 1 kan online verder, en ook de gegevens van partner 2 invullen
        assertThat(marriageIntakeService.resolveAccess(dossierId, BSN_PARTNER_1).scenario())
                .isEqualTo(DossierAccessOutcome.Scenario.GRANTED);
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 2, "Smith - Van Muiswinkel");
        assertThat(partner(dossierId, 2).gekozenAchternaam()).isEqualTo("Smith - Van Muiswinkel");
    }

    @Test
    void create_bsnNietInBrp_wordtGeweigerd() {
        assertThatThrownBy(() -> dossierAdministrationService.create(new CreateBalieDossierDto(AanmaakKanaal.VIDEO,
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), BSN_NIET_IN_BRP, BSN_PARTNER_2,
                null, null, null, null, CeremonieTaal.NEDERLANDS, 4)))
                .isInstanceOf(PartnerNietInBrpException.class);
    }

    @Test
    void create_partnerMetBestaandDossier_wordtGeweigerd() {
        testData.maakConceptDossier();

        assertThatThrownBy(() -> dossierAdministrationService.create(new CreateBalieDossierDto(AanmaakKanaal.BALIE,
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), BSN_PARTNER_1, CompleetDossierTestData.BSN_PARTNER_1,
                null, null, null, null, CeremonieTaal.NEDERLANDS, 4)))
                .isInstanceOf(PartnerHeeftAlDossierException.class);
    }

    @Test
    void findDetail_legtInzageVast() {
        UUID dossierId = testData.maakConceptDossier();

        dossierAdministrationService.findDetail(dossierId);

        assertThat(dossierInzageRepository.findMedewerkers(dossierId, InzageActie.DOSSIER_BEKEKEN))
                .singleElement()
                .isEqualTo("medewerker");
    }

    @Test
    void baliedossier_kanCompleetGemaaktEnIngediendWorden() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        testData.maakBeschikbaarheidVoorKleinHuwelijk();
        LocalDateTime slot = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();
        dossierAdministrationService.updateAfspraak(dossierId, slot.toLocalDate(), slot.toLocalTime());
        dossierAdministrationService.updateGetuigen(dossierId, List.of(
                getuige(1, "Kwik van Willegenburgh"),
                getuige(2, "Kwek van Willegenburgh")));
        for (int volgorde = 1; volgorde <= 2; volgorde++) {
            PartnerGegevensDto partner = partner(dossierId, volgorde);
            dossierAdministrationService.updatePartner(dossierId, new ChangePartnerDto(volgorde, partner.versie(),
                    "Smith", null, null,
                    partner.buitenlandsPersoonsnummer(), partner.bsn() == null ? PERSOONSGEGEVENS : null, false));
        }

        dossierAdministrationService.updateCeremonie(dossierId,
                new ChangeCeremonieDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN),
                        CeremonieTaal.NEDERLANDS, 4, null, null));

        dossierAdministrationService.dienIn(dossierId);

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.status()).isEqualTo(DossierStatus.INGEDIEND);
        assertThat(detail.datumTijdHuwelijk()).isEqualTo(slot);
    }

    @Test
    void medewerker_kanHuidigeAfspraakOpnieuwOpslaan() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.dienIn(dossierId);
        LocalDateTime huidig = dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk();

        assertThat(dossierAdministrationService.findBeschikbareTijden(dossierId, huidig.toLocalDate()))
                .contains(huidig.toLocalTime());

        dossierAdministrationService.updateAfspraak(dossierId, huidig.toLocalDate(), huidig.toLocalTime());

        assertThat(dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk()).isEqualTo(huidig);
    }

    @Test
    void medewerker_kanIngediendDossierWijzigen() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.dienIn(dossierId);

        dossierAdministrationService.updateGetuigen(dossierId, List.of(
                getuige(1, "Kwak van Willegenburgh"),
                getuige(2, "Kwek van Willegenburgh")));
        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(true, false, null, true));

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.status()).isEqualTo(DossierStatus.INGEDIEND);
        assertThat(detail.getuigen()).extracting(g -> g.naam()).contains("Kwak van Willegenburgh");
        assertThat(detail.extraKeuzes().ringenUitwisselen()).isTrue();
        assertThat(detail.extraKeuzes().internationaleAkte()).isTrue();
        // De prijs van de akte ligt vast op het tarief van de indieningsdatum
        assertThat(marriageIntakeService.findInternationaleAktePrijs(dossierId)).isNotNull();
    }

    @Test
    void updateGetuigen_slaatPersoonsgegevensOp() {
        UUID dossierId = testData.maakConceptDossier();

        dossierAdministrationService.updateGetuigen(dossierId, List.of(
                new ChangeGetuigeDto(1, "Kwik van Willegenburgh", "Kwik Donald", "van Willegenburgh",
                        LocalDate.of(2000, 1, 31), new Postcode("SW1A 1AA"), "Londen", "Verenigd Koninkrijk",
                        new BurgerServiceNummer("999990007")),
                new ChangeGetuigeDto(2, null, null, null, null, null, null, "Nederland", null)));

        assertThat(dossierAdministrationService.findDetail(dossierId).getuigen())
                .containsExactly(new DetailGetuigeDto(1, "Kwik van Willegenburgh", "Kwik Donald", "van Willegenburgh",
                        LocalDate.of(2000, 1, 31), new Postcode("SW1A 1AA"), "Londen", "Verenigd Koninkrijk",
                        new BurgerServiceNummer("999990007")));
    }

    @Test
    void updateGetuigen_slaatGetuigeOpMetAlleenBsn() {
        UUID dossierId = testData.maakConceptDossier();
        BurgerServiceNummer bsn = new BurgerServiceNummer("999990007");

        dossierAdministrationService.updateGetuigen(dossierId, List.of(
                new ChangeGetuigeDto(1, null, null, null, null, null, null, "Nederland", bsn)));

        assertThat(dossierAdministrationService.findDetail(dossierId).getuigen())
                .extracting(DetailGetuigeDto::bsn)
                .containsExactly(bsn);
    }

    @Test
    void updateGetuigen_bewaartGetuigeZonderNaamAlsErIetsAndersIsIngevuld() {
        UUID dossierId = testData.maakConceptDossier();

        dossierAdministrationService.updateGetuigen(dossierId, List.of(
                new ChangeGetuigeDto(1, null, null, null, null, null, "Rotterdam", "Nederland", null)));

        assertThat(dossierAdministrationService.findDetail(dossierId).getuigen())
                .extracting(DetailGetuigeDto::woonplaats)
                .containsExactly("Rotterdam");
    }

    @Test
    void updatePartner_metVerouderdeVersie_wordtGeweigerd() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        long versie = partner(dossierId, 1).versie();
        dossierAdministrationService.updatePartner(dossierId, new ChangePartnerDto(1, versie, null,
                new Telefoonnummer("0612345678"), null, null, null, false));

        assertThatThrownBy(() -> dossierAdministrationService.updatePartner(dossierId, new ChangePartnerDto(1, versie,
                null, new Telefoonnummer("0687654321"), null, null, null, false)))
                .isInstanceOf(org.springframework.dao.OptimisticLockingFailureException.class);
    }

    @Test
    void updatePartner_persoonsgegevensVanPartnerMetBsnKomenUitDeBrp() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();

        assertThatThrownBy(() -> dossierAdministrationService.updatePartner(dossierId, new ChangePartnerDto(1,
                partner(dossierId, 1).versie(), null, null, null, null, PERSOONSGEGEVENS, false)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void bestand_toevoegenDownloadenEnVerwijderen() {
        UUID dossierId = testData.maakConceptDossier();
        byte[] pdf = "%PDF-1.7 paspoort".getBytes(StandardCharsets.US_ASCII);

        long bestandId = dossierAdministrationService.createBestand(dossierId,
                new CreateDossierBestandDto("C:\\Scans\\paspoort.pdf", DossierBijlageType.GETUIGENLEGITIMATIE,
                        new BijlageOpmerking("Paspoort van de getuige"), pdf));

        assertThat(dossierAdministrationService.findDetail(dossierId).bestanden()).singleElement().satisfies(b -> {
            assertThat(b.bestandsnaam()).isEqualTo("paspoort.pdf");
            assertThat(b.bestandType()).isEqualTo(DossierBestandType.PDF);
            assertThat(b.bijlageType()).isEqualTo(DossierBijlageType.GETUIGENLEGITIMATIE);
            assertThat(b.opmerking()).isEqualTo(new BijlageOpmerking("Paspoort van de getuige"));
            assertThat(b.toegevoegdDoor()).isEqualTo("medewerker");
        });

        DossierBestandDto bestand = dossierAdministrationService.findBestand(dossierId, bestandId);
        assertThat(bestand.inhoud()).isEqualTo(pdf);
        assertThat(dossierInzageRepository.findMedewerkers(dossierId, InzageActie.BESTAND_GEDOWNLOAD))
                .hasSize(1);

        dossierAdministrationService.deleteBestand(dossierId, bestandId);
        assertThat(dossierAdministrationService.findDetail(dossierId).bestanden()).isEmpty();
    }

    @Test
    void bestand_nietToegestaanOfHernoemd_wordtGeweigerd() {
        UUID dossierId = testData.maakConceptDossier();

        assertThatThrownBy(() -> dossierAdministrationService.createBestand(dossierId,
                new CreateDossierBestandDto("programma.exe", DossierBijlageType.OVERIGE, null,
                        "MZ".getBytes(StandardCharsets.US_ASCII))))
                .isInstanceOf(BestandNietToegestaanException.class)
                .hasMessageContaining("niet toegestaan");
        assertThatThrownBy(() -> dossierAdministrationService.createBestand(dossierId,
                new CreateDossierBestandDto("hernoemd.pdf", DossierBijlageType.OVERIGE, null,
                        "PK\u0003\u0004".getBytes(StandardCharsets.ISO_8859_1))))
                .isInstanceOf(BestandNietToegestaanException.class)
                .hasMessageContaining("past niet bij de extensie");
    }

    @Test
    void bestand_vanAnderDossier_kanNietWordenOpgevraagd() {
        UUID dossierId = testData.maakConceptDossier();
        long bestandId = dossierAdministrationService.createBestand(dossierId,
                new CreateDossierBestandDto("paspoort.pdf", DossierBijlageType.OVERIGE, null,
                        "%PDF-1.7".getBytes(StandardCharsets.US_ASCII)));
        UUID anderDossier = maakDossierMetPartnerZonderBsn();

        assertThatThrownBy(() -> dossierAdministrationService.findBestand(anderDossier, bestandId))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void notitie_wordtOnveranderlijkOpgeslagenEnNieuwsteStaatBovenaan() {
        UUID dossierId = testData.maakConceptDossier();
        String oudste = "Eerste notitie";
        String nieuwste = "Tweede notitie";

        dossierAdministrationService.createNotitie(dossierId, new CreateDossierNotitieDto(oudste));
        dossierAdministrationService.createNotitie(dossierId, new CreateDossierNotitieDto(nieuwste));

        assertThat(dossierAdministrationService.findNotities(dossierId))
                .extracting(ListDossierNotitieDto::tekst)
                .containsExactly(nieuwste, oudste);
        assertThat(dossierAdministrationService.findNotities(dossierId).getFirst())
                .satisfies(notitie -> {
                    assertThat(notitie.gebruikersnaam()).isEqualTo("medewerker");
                    assertThat(notitie.aangemaaktOp()).isNotNull();
                });
    }

    @Test
    void notitie_magMaximaalTienduizendTekensBevatten() {
        UUID dossierId = testData.maakConceptDossier();
        String tekst = "x".repeat(CreateDossierNotitieDto.MAX_LENGTE);

        dossierAdministrationService.createNotitie(dossierId, new CreateDossierNotitieDto(tekst));

        assertThat(dossierAdministrationService.findNotities(dossierId))
                .singleElement()
                .extracting(ListDossierNotitieDto::tekst)
                .isEqualTo(tekst);
    }

    @Test
    void notitie_telPerRegeleindeEenTeken_enBewaartGenormaliseerdeTekst() {
        UUID dossierId = testData.maakConceptDossier();
        String browserTekst = "x\r\n".repeat(CreateDossierNotitieDto.MAX_LENGTE / 2 - 1) + "xx";
        String verwacht = "x\n".repeat(CreateDossierNotitieDto.MAX_LENGTE / 2 - 1) + "xx";

        dossierAdministrationService.createNotitie(dossierId, new CreateDossierNotitieDto(browserTekst));

        assertThat(browserTekst.length()).isGreaterThan(CreateDossierNotitieDto.MAX_LENGTE);
        assertThat(verwacht.length()).isEqualTo(CreateDossierNotitieDto.MAX_LENGTE);
        assertThat(dossierAdministrationService.findNotities(dossierId))
                .singleElement()
                .extracting(ListDossierNotitieDto::tekst)
                .isEqualTo(verwacht);
    }

    @Test
    void notitie_metMeerDanTienduizendTekensNaNormalisatie_wordtGeweigerd() {
        UUID dossierId = testData.maakConceptDossier();
        String tekst = "x\r\n".repeat(CreateDossierNotitieDto.MAX_LENGTE / 2) + "xx";

        assertThatThrownBy(() -> dossierAdministrationService.createNotitie(dossierId,
                new CreateDossierNotitieDto(tekst)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void notitie_behoudtTabsEnInspringingBinnenDeTekst() {
        UUID dossierId = testData.maakConceptDossier();
        String tekst = "𝗜𝗻𝗳𝗼𝗿𝗺𝗮𝘁𝗶𝗲 𝗽𝗮𝗿𝘁𝗻𝗲𝗿\n𝘗𝘦𝘳𝘴𝘰𝘰𝘯𝘴𝘨𝘦𝘨𝘦𝘷𝘦𝘯𝘴\n\tNaam:\tEl Alhad\n    Geboortedatum: 01-01-1985";

        dossierAdministrationService.createNotitie(dossierId, new CreateDossierNotitieDto(tekst));

        assertThat(dossierAdministrationService.findNotities(dossierId))
                .singleElement()
                .extracting(ListDossierNotitieDto::tekst)
                .isEqualTo(tekst);
    }

    @Test
    void notitie_verwijdertWitruimteEnLegeRegelsAanBeginEnEind() {
        UUID dossierId = testData.maakConceptDossier();

        dossierAdministrationService.createNotitie(dossierId,
                new CreateDossierNotitieDto("\r\n\r\n  regel 1\r\n\r\nregel 2 \r\n\r\n"));

        assertThat(dossierAdministrationService.findNotities(dossierId))
                .singleElement()
                .extracting(ListDossierNotitieDto::tekst)
                .isEqualTo("regel 1\n\nregel 2");
    }

    @Test
    void notitie_metMeerDanTienduizendTekensOfZonderTekst_wordtGeweigerd() {
        UUID dossierId = testData.maakConceptDossier();

        assertThatThrownBy(() -> dossierAdministrationService.createNotitie(dossierId,
                new CreateDossierNotitieDto("x".repeat(CreateDossierNotitieDto.MAX_LENGTE + 1))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("10.000");
        assertThatThrownBy(() -> dossierAdministrationService.createNotitie(dossierId,
                new CreateDossierNotitieDto(" \n")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void updateCeremonie_legtTaalEnAantalBezoekersVast() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();
        long huwelijkstypeId = huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT);

        dossierAdministrationService.updateCeremonie(dossierId,
                new ChangeCeremonieDto(RegistratieType.HUWELIJK, huwelijkstypeId,
                        CeremonieTaal.ENGELS, 6, null, null));

        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.huwelijkstypeId()).isEqualTo(huwelijkstypeId);
        assertThat(detail.ceremonieSoort()).isEqualTo(CeremonieSoort.MIDDELGROOT);
        assertThat(detail.taal()).isEqualTo(CeremonieTaal.ENGELS);
        assertThat(detail.aantalBezoekers()).isEqualTo(6);
    }

    @Test
    void updateCeremonie_weigertMeerBezoekersDanHetMaximum() {
        UUID dossierId = maakDossierMetPartnerZonderBsn();

        assertThatThrownBy(() -> dossierAdministrationService.updateCeremonie(dossierId,
                new ChangeCeremonieDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN),
                        CeremonieTaal.ENGELS, 9, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void createPartner_zonderBsn_behoudtHetDossierEnLegtContactgegevensEnControleVast() {
        UUID dossierId = testData.maakConceptDossier();

        long partnerId = dossierAdministrationService.createPartner(dossierId, new CreatePartnerDto(null,
                PERSOONSNUMMER, PERSOONSGEGEVENS, new Telefoonnummer("0612345678"), null, true));

        assertThat(partnerId).isPositive();
        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);
        assertThat(detail.taal()).isEqualTo(CeremonieTaal.NEDERLANDS);
        assertThat(detail.partners()).hasSize(2);
        DetailPartnerDto partner2 = detail.partners().get(1);
        assertThat(partner2.gegevens().achternaam()).isEqualTo("Smith");
        assertThat(partner2.gegevens().telefoonnummer()).isEqualTo(new Telefoonnummer("0612345678"));
        assertThat(partner2.identiteitGecontroleerdDoor()).isEqualTo("medewerker");
        assertThat(partner2.identiteitNogControleren()).isFalse();
        assertThat(detail.ontbrekendeOnderdelen())
                .doesNotContain(OntbrekendOnderdeel.PARTNER_GEKOPPELD, OntbrekendOnderdeel.IDENTITEIT);
        // De uitnodiging is vervallen
        assertThat(marriageIntakeService.resolveAccess(dossierId, BSN_PARTNER_2).scenario())
                .isEqualTo(DossierAccessOutcome.Scenario.NOT_AUTHORIZED);
    }

    @Test
    void createPartner_metBsn_haaltPersoonsgegevensUitDeBrpEnGeeftToegang() {
        UUID dossierId = testData.maakConceptDossier();

        dossierAdministrationService.createPartner(dossierId, partnerMetBsn(BSN_PARTNER_2, true));

        assertThat(partner(dossierId, 2).achternaam()).isEqualTo("De Vries");
        assertThat(marriageIntakeService.resolveAccess(dossierId, BSN_PARTNER_2).scenario())
                .isEqualTo(DossierAccessOutcome.Scenario.GRANTED);
    }

    @Test
    void createPartner_zonderIdentiteitscontrole_blokkeertIndienenTotDeControleIsVastgelegd() {
        testData.maakBeschikbaarheidVoorKleinHuwelijk();
        UUID dossierId = testData.maakConceptDossier();
        LocalDateTime slot = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();
        dossierAdministrationService.updateAfspraak(dossierId, slot.toLocalDate(), slot.toLocalTime());
        dossierAdministrationService.updateGetuigen(dossierId, List.of(
                getuige(1, "Kwik van Willegenburgh"), getuige(2, "Kwek van Willegenburgh")));
        marriageIntakeService.slaAantalBezoekersOp(dossierId, 4);
        dossierAdministrationService.createPartner(dossierId, partnerMetBsn(BSN_PARTNER_2, false));
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 1, "Jansen");
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 2, "Jansen");

        assertThat(dossierAdministrationService.findDetail(dossierId).ontbrekendeOnderdelen())
                .containsExactly(OntbrekendOnderdeel.IDENTITEIT);
        assertThatThrownBy(() -> dossierAdministrationService.dienIn(dossierId))
                .isInstanceOf(DossierNietCompleetException.class);

        dossierAdministrationService.updatePartner(dossierId, new ChangePartnerDto(2, partner(dossierId, 2).versie(),
                "Jansen", null, null, null, null, true));
        assertThat(dossierAdministrationService.findDetail(dossierId).partners().get(1)).satisfies(partner -> {
            assertThat(partner.identiteitNogControleren()).isFalse();
            assertThat(partner.identiteitGecontroleerdDoor()).isEqualTo("medewerker");
            assertThat(partner.identiteitGecontroleerdOp()).isNotNull();
        });
        dossierAdministrationService.dienIn(dossierId);
        assertThat(marriageIntakeService.findStatus(dossierId)).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    void createPartner_bijTweePartnersOfAfgerondDossier_wordtGeweigerd() {
        UUID metTweePartners = maakDossierMetPartnerZonderBsn();
        UUID geannuleerd = testData.maakConceptDossier();
        dossierAdministrationService.annuleer(geannuleerd);

        assertThatThrownBy(() -> dossierAdministrationService.createPartner(metTweePartners,
                partnerMetBsn(BSN_PARTNER_2, true)))
                .isInstanceOf(PartnerToevoegenNietMogelijkException.class);
        assertThatThrownBy(() -> dossierAdministrationService.createPartner(geannuleerd,
                partnerMetBsn(BSN_PARTNER_2, true)))
                .isInstanceOf(DossierNietWijzigbaarException.class);
    }

    @Test
    void createPartner_dieAlEenEigenDossierHeeft_wordtGeweigerd() {
        UUID dossierId = testData.maakConceptDossier();
        UUID eigenDossier = testData.maakConceptDossier(BSN_PARTNER_2);

        assertThatThrownBy(() -> dossierAdministrationService.createPartner(dossierId,
                partnerMetBsn(BSN_PARTNER_2, true)))
                .isInstanceOf(PartnerHeeftAlDossierException.class);
        assertThat(marriageIntakeService.findStatus(eigenDossier)).isEqualTo(DossierStatus.CONCEPT);
    }

    private static CreatePartnerDto partnerMetBsn(BurgerServiceNummer bsn, boolean identiteitGecontroleerd) {
        return new CreatePartnerDto(bsn, null, null, null, null, identiteitGecontroleerd);
    }

    private UUID maakDossierMetPartnerZonderBsn() {
        return dossierAdministrationService.create(new CreateBalieDossierDto(AanmaakKanaal.BALIE,
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), BSN_PARTNER_1, null, PERSOONSNUMMER,
                PERSOONSGEGEVENS, null, null, CeremonieTaal.NEDERLANDS, 4));
    }

    private PartnerGegevensDto partner(UUID dossierId, int volgorde) {
        return dossierAdministrationService.findDetail(dossierId).partners().stream()
                .map(DetailPartnerDto::gegevens)
                .filter(p -> p.volgorde() == volgorde)
                .findFirst()
                .orElseThrow();
    }

    private static ChangeGetuigeDto getuige(int volgnummer, String naam) {
        return new ChangeGetuigeDto(volgnummer, naam, null, null, null, null, null, "Nederland", null);
    }
}
