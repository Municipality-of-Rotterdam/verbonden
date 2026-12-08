package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.ChangeIntakeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.OntbrekendOnderdeel;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.application.MarriageTypeAdministrationService;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.ChangeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.domain.HuwelijkstypeInGebruikException;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@VerbondenIntegrationTest
@Transactional
class TaalEnAantalBezoekersIntegrationTest {

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private MarriageTypeAdministrationService marriageTypeAdministrationService;

    @Autowired
    private EntityManager entityManager;

    @Test
    void intakeBewaartEnWijzigtHetGekozenHuwelijkstype() {
        long klein = huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN);
        long middel = huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT);
        UUID dossierId = marriageIntakeService.create(new CreateDossierDto(
                RegistratieType.HUWELIJK, klein, null, new BurgerServiceNummer("999990007")));
        entityManager.flush();
        entityManager.clear();

        assertThat(dossierAdministrationService.findDetail(dossierId).huwelijkstypeId()).isEqualTo(klein);
        marriageIntakeService.updateIntake(dossierId, new ChangeIntakeDto(RegistratieType.HUWELIJK, middel, null));
        entityManager.flush();
        entityManager.clear();

        assertThat(dossierAdministrationService.findDetail(dossierId).huwelijkstypeId()).isEqualTo(middel);
        assertThat(marriageIntakeService.findByDossierId(dossierId).ceremonieSoort())
                .isEqualTo(CeremonieSoort.MIDDELGROOT);
    }

    @Test
    void ceremonieSoortVanEenGebruiktHuwelijkstypeKanNietWordenGewijzigd() {
        long klein = huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN);
        long groot = huwelijkstypeId(marriageIntakeService, CeremonieSoort.GROOT);
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);
        ChangeMarriageTypeDto type = marriageTypeAdministrationService.findById(klein).orElseThrow();
        marriageTypeAdministrationService.delete(groot);
        entityManager.flush();
        assertThat(marriageIntakeService.findByDossierId(dossierId).ceremonieSoort()).isEqualTo(type.soort());
        assertThatThrownBy(() -> marriageTypeAdministrationService.update(new ChangeMarriageTypeDto(
                type.id(), CeremonieSoort.GROOT, type.titel(), type.tekst(), type.prijs(), type.url(),
                type.locatieId(), type.active())))
                .isInstanceOf(HuwelijkstypeInGebruikException.class);
    }

    @Test
    void gebruiktHuwelijkstypeKanNietWordenVerwijderd() {
        long klein = huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN);
        maakDossier(CeremonieSoort.KLEIN);

        assertThatThrownBy(() -> marriageTypeAdministrationService.delete(klein))
                .isInstanceOf(HuwelijkstypeInGebruikException.class);
    }

    @Test
    void nieuwKleinDossier_heeftStandaardVierBezoekersEnMistTaal() {
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);

        assertThat(marriageIntakeService.findByDossierId(dossierId).ontbrekendeOnderdelen())
                .contains(OntbrekendOnderdeel.TAAL)
                .doesNotContain(OntbrekendOnderdeel.AANTAL_BEZOEKERS);
        assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers()).isEqualTo(4);
    }

    @Test
    void taalEnAantalBezoekers_wordenBijHetDossierOpgeslagen() {
        UUID dossierId = maakDossier(CeremonieSoort.MIDDELGROOT);

        marriageIntakeService.slaTaalOp(dossierId, CeremonieTaal.FRANS);
        marriageIntakeService.slaAantalBezoekersOp(dossierId, 6);

        var dossier = marriageIntakeService.findByDossierId(dossierId);
        assertThat(dossier.taal()).isEqualTo(CeremonieTaal.FRANS);
        assertThat(dossier.aantalBezoekers()).isEqualTo(6);
        assertThat(dossier.ontbrekendeOnderdelen())
                .doesNotContain(OntbrekendOnderdeel.TAAL, OntbrekendOnderdeel.AANTAL_BEZOEKERS);
    }

    @ParameterizedTest(name = "{0}: {1} bezoekers toegestaan = {2}")
    @CsvSource({
            "KLEIN, 3, false",
            "KLEIN, 4, true",
            "KLEIN, 8, true",
            "KLEIN, 9, false",
            "MIDDELGROOT, 5, false",
            "MIDDELGROOT, 6, true",
            "MIDDELGROOT, 16, true",
            "MIDDELGROOT, 17, false",
            "GROOT, 5, false",
            "GROOT, 6, true",
            "GROOT, 100, true",
            "GROOT, 101, false",
            "GROOT, -1, false"})
    void aantalBezoekers_isBeperktDoorHetMinimumEnMaximumVanDeCeremonie(CeremonieSoort soort, int aantal, boolean toegestaan) {
        UUID dossierId = maakDossier(soort);

        if (toegestaan) {
            marriageIntakeService.slaAantalBezoekersOp(dossierId, aantal);
            assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers())
                    .isEqualTo(soort == CeremonieSoort.KLEIN ? 4 : aantal);
        } else {
            assertThatThrownBy(() -> marriageIntakeService.slaAantalBezoekersOp(dossierId, aantal))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void kleinereCeremonie_latHetTeGroteAantalBezoekersVervallen() {
        UUID dossierId = maakDossier(CeremonieSoort.GROOT);
        marriageIntakeService.slaAantalBezoekersOp(dossierId, 40);

        marriageIntakeService.updateIntake(dossierId,
                new ChangeIntakeDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), null));

        assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers()).isEqualTo(4);
    }

    @Test
    void kleineCeremonie_volgtTolkkeuzeOokNaWisselenVanCeremonie() {
        UUID dossierId = maakDossier(CeremonieSoort.MIDDELGROOT);
        marriageIntakeService.slaTaalOp(dossierId, CeremonieTaal.ANDERS);
        marriageIntakeService.slaAantalBezoekersOp(dossierId, 8);

        marriageIntakeService.updateIntake(dossierId,
                new ChangeIntakeDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), null));
        assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers()).isEqualTo(5);

        marriageIntakeService.slaTaalOp(dossierId, CeremonieTaal.NEDERLANDS);
        assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers()).isEqualTo(4);
        marriageIntakeService.slaTaalOp(dossierId, CeremonieTaal.ANDERS);
        assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers()).isEqualTo(5);
        marriageIntakeService.slaAantalBezoekersOp(dossierId, 8);
        assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers()).isEqualTo(5);
    }

    @Test
    void anderCeremonie_latHetTeKleineAantalBezoekersVervallen() {
        UUID dossierId = maakDossier(CeremonieSoort.KLEIN);
        marriageIntakeService.slaAantalBezoekersOp(dossierId, 4);

        marriageIntakeService.updateIntake(dossierId,
                new ChangeIntakeDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT), null));

        assertThat(marriageIntakeService.findByDossierId(dossierId).aantalBezoekers()).isNull();
    }

    private UUID maakDossier(CeremonieSoort soort) {
        return marriageIntakeService.create(new CreateDossierDto(
                RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, soort), null, new BurgerServiceNummer("999990007")));
    }
}
