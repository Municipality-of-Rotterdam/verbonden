package nl.rotterdam.verbonden.core.integration_test;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveExtrasDto;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.location_administration.application.LocationAdministrationService;
import nl.rotterdam.verbonden.core.features.location_administration.domain.CreateBeschikbaarheidDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveGetuigenDto;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;

/**
 * Maakt via de services dossiers aan voor tests rond het indienen en beoordelen van een aanvraag.
 */
@Component
public class CompleetDossierTestData {

    public static final BurgerServiceNummer BSN_PARTNER_1 = new BurgerServiceNummer("999990020");
    public static final BurgerServiceNummer BSN_PARTNER_2 = new BurgerServiceNummer("999990032");

    private final MarriageIntakeService marriageIntakeService;
    private final LocationAdministrationService locationAdministrationService;
    private final Clock clock;

    CompleetDossierTestData(MarriageIntakeService marriageIntakeService,
                            LocationAdministrationService locationAdministrationService,
                            Clock clock) {
        this.marriageIntakeService = marriageIntakeService;
        this.locationAdministrationService = locationAdministrationService;
        this.clock = clock;
    }

    /**
     * Een klein huwelijk met alleen partner 1: nog niet compleet.
     */
    public UUID maakConceptDossier() {
        return maakConceptDossier(BSN_PARTNER_1);
    }

    public UUID maakConceptDossier(BurgerServiceNummer bsn) {
        long locatieId = marriageIntakeService.findAllMarriageTypes().stream()
                .filter(mt -> mt.soort() == CeremonieSoort.KLEIN)
                .map(IntakeMarriageTypeDto::locatieId)
                .findFirst()
                .orElseThrow();
        UUID dossierId = marriageIntakeService.create(
                new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), locatieId, bsn));
        marriageIntakeService.slaTaalOp(dossierId, CeremonieTaal.NEDERLANDS);
        return dossierId;
    }

    /**
     * Een klein huwelijk met datum, locatie, beide partners met gekozen achternaam en twee getuigen.
     */
    public UUID maakCompleetDossier() {
        maakBeschikbaarheidVoorKleinHuwelijk();
        return maakCompleetDossier(BSN_PARTNER_1, BSN_PARTNER_2);
    }

    public UUID maakCompleetDossier(BurgerServiceNummer bsn1, BurgerServiceNummer bsn2) {
        UUID dossierId = maakConceptDossier(bsn1);
        LocalDateTime slot = marriageIntakeService.findAllBeschikbareSlots(dossierId).iterator().next();
        marriageIntakeService.slaAfspraakOp(dossierId, slot.toLocalDate(), slot.toLocalTime());

        marriageIntakeService.acceptInvitation(dossierId, bsn2);
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 1, "Jansen");
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 2, "Jansen");
        marriageIntakeService.slaGetuigenOp(dossierId, List.of(
                new SaveGetuigenDto(1, "Kwik van Willegenburgh"),
                new SaveGetuigenDto(2, "Kwek van Willegenburgh")));
        marriageIntakeService.slaAantalBezoekersOp(dossierId, 4);
        return dossierId;
    }

    /**
     * Een compleet dossier waarvoor betaald moet worden: een klein huwelijk is gratis, de internationale akte niet.
     */
    public UUID maakCompleetBetaaldDossier() {
        UUID dossierId = maakCompleetDossier();
        marriageIntakeService.slaExtrasOp(dossierId, new SaveExtrasDto(false, false, null, true));
        return dossierId;
    }

    /**
     * Elke dag van 9:00 tot 10:00 tijdsloten van 10 minuten op de locatie van een klein huwelijk.
     */
    public void maakBeschikbaarheidVoorKleinHuwelijk() {
        long locatieId = marriageIntakeService.findAllMarriageTypes().stream()
                .filter(mt -> mt.soort() == CeremonieSoort.KLEIN)
                .map(IntakeMarriageTypeDto::locatieId)
                .findFirst()
                .orElseThrow();

        for (DayOfWeek dag : DayOfWeek.values()) {
            locationAdministrationService.createBeschikbaarheid(new CreateBeschikbaarheidDto(
                    locatieId, CeremonieSoort.KLEIN, dag, LocalTime.of(9, 0), LocalTime.of(10, 0), 10,
                    Bedrag.ZERO, LocalDate.now(clock).minusMonths(1), LocalDate.now(clock).plusYears(2)));
        }
    }
}
