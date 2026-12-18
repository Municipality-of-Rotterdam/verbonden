package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.ChangeIntakeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.OntbrekendOnderdeel;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveExtrasDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveGetuigenDto;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData.BSN_PARTNER_1;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Bij een andere ceremonie passen de datum, de getuigen, het aantal mensen en de extra's mogelijk niet meer. Die
 * vervallen, zodat de burger ze opnieuw invult.
 */
@VerbondenIntegrationTest
@Transactional
class CeremonieWijzigenIntegrationTest {

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private CompleetDossierTestData testData;

    @Test
    void andereCeremonie_wistDatumGetuigenAantalMensenEnExtras() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        marriageIntakeService.slaExtrasOp(dossierId, new SaveExtrasDto(true, false, null, true));
        marriageIntakeService.markeerExtrasDoorlopen(dossierId);
        assertThat(marriageIntakeService.findByDossierId(dossierId).heeftKeuzesDieBijDeCeremonieHoren()).isTrue();

        marriageIntakeService.updateIntake(dossierId, new ChangeIntakeDto(RegistratieType.HUWELIJK,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT), null));

        DossierSamenvattingDto dossier = marriageIntakeService.findByDossierId(dossierId);
        assertThat(dossier.ceremonieSoort()).isEqualTo(CeremonieSoort.MIDDELGROOT);
        assertThat(dossier.datumTijdHuwelijk()).isNull();
        assertThat(dossier.locatiePrijs()).isNull();
        assertThat(marriageIntakeService.findGetuigen(dossierId)).isEmpty();
        assertThat(dossier.getuigenBevestigd()).isFalse();
        assertThat(dossier.getuigenGedeeltelijkIngevuld()).isFalse();
        assertThat(dossier.aantalBezoekers()).isNull();
        assertThat(dossier.extras()).isEmpty();
        assertThat(dossier.extrasDoorlopen()).isFalse();
        assertThat(dossier.heeftKeuzesDieBijDeCeremonieHoren()).isFalse();
        assertThat(dossier.ontbrekendeOnderdelen())
                .contains(OntbrekendOnderdeel.AANTAL_BEZOEKERS);
        // Taal en partners horen niet bij de ceremonie en blijven staan
        assertThat(dossier.taal()).isNotNull();
        assertThat(dossier.partnerGekoppeld()).isTrue();
        assertThat(dossier.aantalGekozenAchternamen()).isEqualTo(2);
    }

    /**
     * Van vier getuigen bij een middelgrote ceremonie naar een kleine ceremonie: daar horen er twee bij.
     */
    @Test
    void kleinereCeremonie_wistDeGetuigen() {
        UUID dossierId = marriageIntakeService.create(new CreateDossierDto(RegistratieType.HUWELIJK,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.MIDDELGROOT), null, BSN_PARTNER_1));
        marriageIntakeService.slaGetuigenOp(dossierId, List.of(
                new SaveGetuigenDto(1, "Kwik van Willegenburgh"),
                new SaveGetuigenDto(2, "Kwek van Willegenburgh"),
                new SaveGetuigenDto(3, "Kwak van Willegenburgh"),
                new SaveGetuigenDto(4, "Guus Geluk")));
        marriageIntakeService.slaAantalBezoekersOp(dossierId, 7);

        marriageIntakeService.updateIntake(dossierId, new ChangeIntakeDto(RegistratieType.HUWELIJK,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), kleinLocatieId()));

        DossierSamenvattingDto dossier = marriageIntakeService.findByDossierId(dossierId);
        assertThat(marriageIntakeService.findGetuigen(dossierId)).isEmpty();
        assertThat(dossier.getuigenBevestigd()).isFalse();
        // Een kleine ceremonie heeft een vast aantal bezoekers (4, of 5 met een tolk); het gekozen aantal 7 vervalt
        assertThat(dossier.aantalBezoekers()).isEqualTo(4);
    }

    @Test
    void zelfdeCeremonieOpnieuwKiezen_laatAllesStaan() {
        UUID dossierId = testData.maakCompleetDossier();
        marriageIntakeService.slaExtrasOp(dossierId, new SaveExtrasDto(true, false, null, false));
        DossierSamenvattingDto voor = marriageIntakeService.findByDossierId(dossierId);

        marriageIntakeService.updateIntake(dossierId, new ChangeIntakeDto(RegistratieType.HUWELIJK,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), kleinLocatieId()));

        DossierSamenvattingDto na = marriageIntakeService.findByDossierId(dossierId);
        assertThat(na.datumTijdHuwelijk()).isEqualTo(voor.datumTijdHuwelijk());
        assertThat(marriageIntakeService.findGetuigen(dossierId)).hasSize(2);
        assertThat(na.aantalBezoekers()).isEqualTo(voor.aantalBezoekers());
        assertThat(na.extras()).isEqualTo(voor.extras());
        assertThat(na.compleet()).isTrue();
    }

    @Test
    void geregistreerdPartnerschap_wistDeInternationaleAkte() {
        UUID dossierId = testData.maakCompleetBetaaldDossier();
        assertThat(marriageIntakeService.findByDossierId(dossierId).extras()).isNotEmpty();

        marriageIntakeService.updateIntake(dossierId, new ChangeIntakeDto(RegistratieType.GEREGISTREERD_PARTNERSCHAP,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), kleinLocatieId()));

        DossierSamenvattingDto dossier = marriageIntakeService.findByDossierId(dossierId);
        assertThat(dossier.extras()).isEmpty();
        assertThat(dossier.datumTijdHuwelijk()).isNotNull();
        assertThat(marriageIntakeService.findGetuigen(dossierId)).hasSize(2);
    }

    private long kleinLocatieId() {
        return marriageIntakeService.findAllMarriageTypes().stream()
                .filter(mt -> mt.soort() == CeremonieSoort.KLEIN)
                .map(IntakeMarriageTypeDto::locatieId)
                .findFirst()
                .orElseThrow();
    }
}
