package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Legt bij het opstarten de ontbrekende namen uit de BRP vast, zodat de dossierslijst ook voor oudere dossiers
 * niet per rij de BRP bevraagt.
 */
@Component
class PartnerBrpNaamAanvuller {

    private static final Logger LOG = LoggerFactory.getLogger(PartnerBrpNaamAanvuller.class);

    private final PartnerBrpNaamService partnerBrpNaamService;

    PartnerBrpNaamAanvuller(PartnerBrpNaamService partnerBrpNaamService) {
        this.partnerBrpNaamService = partnerBrpNaamService;
    }

    @EventListener(ApplicationReadyEvent.class)
    void vulAan() {
        int aangevuld = partnerBrpNaamService.vulOntbrekendeNamenAan();
        if (aangevuld > 0) {
            LOG.info("Naam uit de BRP vastgelegd voor {} partner(s)", aangevuld);
        }
    }
}
