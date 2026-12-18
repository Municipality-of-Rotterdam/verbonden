package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.identity.SysteemTaakUitvoerder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Legt bij het opstarten de ontbrekende namen uit de BRP vast, zodat de dossierslijst ook voor oudere dossiers
 * niet per rij de BRP bevraagt. Bij het opstarten is niemand ingelogd: de BRP wordt bevraagd als systeemtaak
 * {@value #TAAK}.
 */
@Component
class PartnerBrpNaamAanvuller {

    static final String TAAK = "brp-naam-aanvullen";

    private static final Logger LOG = LoggerFactory.getLogger(PartnerBrpNaamAanvuller.class);

    private final PartnerBrpNaamService partnerBrpNaamService;
    private final SysteemTaakUitvoerder systeemTaakUitvoerder;

    PartnerBrpNaamAanvuller(PartnerBrpNaamService partnerBrpNaamService, SysteemTaakUitvoerder systeemTaakUitvoerder) {
        this.partnerBrpNaamService = partnerBrpNaamService;
        this.systeemTaakUitvoerder = systeemTaakUitvoerder;
    }

    @EventListener(ApplicationReadyEvent.class)
    void vulAan() {
        int aangevuld = systeemTaakUitvoerder.voerUitAlsSysteem(TAAK, partnerBrpNaamService::vulOntbrekendeNamenAan);
        if (aangevuld > 0) {
            LOG.info("Naam uit de BRP vastgelegd voor {} partner(s)", aangevuld);
        }
    }
}
