package nl.rotterdam.verbonden.core.features.betaling_administration.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Vraagt op vaste momenten de uitslag op van betalingen die al een tijd op de uitslag van de betaalprovider wachten,
 * voor het geval de melding van de betaalprovider niet is aangekomen.
 * <p>
 * Draait Verbonden op meer nodes, dan vraagt elke node op. Dat kan geen kwaad: opvragen verandert niets bij de
 * betaalprovider, en dezelfde uitslag nog eens verwerken verandert niets in Verbonden.
 */
@Component
class WachtendeBetalingenVerwerker {

    private final BetalingAdministrationService betalingAdministrationService;

    WachtendeBetalingenVerwerker(BetalingAdministrationService betalingAdministrationService) {
        this.betalingAdministrationService = betalingAdministrationService;
    }

    @Scheduled(fixedDelayString = "#{@onlineBetalenConfig.uitslagOpvragenInterval.toMillis()}",
            initialDelayString = "#{@onlineBetalenConfig.uitslagOpvragenInterval.toMillis()}")
    void verwerk() {
        betalingAdministrationService.vraagWachtendeUitslagenOp();
    }
}
