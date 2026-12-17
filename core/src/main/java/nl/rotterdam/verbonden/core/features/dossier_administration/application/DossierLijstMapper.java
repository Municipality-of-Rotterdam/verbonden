package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierZoekResultaat;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierDto;
import nl.rotterdam.verbonden.core.identity.PersonInfo;
import nl.rotterdam.verbonden.core.identity.PersonLookupService;
import nl.rotterdam.verbonden.core.persistence.HuwelijksDossiersPartnerEntity;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Zet repositoryprojecties met BSN's om naar lijstregels met partnernamen.
 */
@Component
class DossierLijstMapper {
    private final PersonLookupService personLookupService;

    DossierLijstMapper(PersonLookupService personLookupService) {
        this.personLookupService = personLookupService;
    }

    ListDossierDto naarListDto(DossierZoekResultaat resultaat) {
        return new ListDossierDto(
                resultaat.dossierId(),
                resultaat.dossiernummer(),
                naamPartner(resultaat.bsnPartner1(), resultaat.brpNaamPartner1(),
                        resultaat.voornamenPartner1(), resultaat.achternaamPartner1()),
                naamPartner(resultaat.bsnPartner2(), resultaat.brpNaamPartner2(),
                        resultaat.voornamenPartner2(), resultaat.achternaamPartner2()),
                resultaat.registratieType(),
                resultaat.ceremonieSoort(),
                resultaat.kanaal(),
                resultaat.aangemaaktOp(),
                resultaat.status(),
                resultaat.ingediendOp(),
                resultaat.behandelaar());
    }

    /**
     * De BRP wordt alleen bevraagd voor een partner met BSN van wie de naam niet is vastgelegd (zie
     * {@link HuwelijksDossiersPartnerEntity#getBrpNaam()}), zodat de lijst niet per rij op de BRP wacht.
     */
    private String naamPartner(BurgerServiceNummer bsn, String brpNaam, String voornamen, String achternaam) {
        if (brpNaam != null) {
            return brpNaam;
        }
        if (bsn != null) {
            return personLookupService.findByBsn(bsn)
                    .map(PersonInfo::naam)
                    .orElse("Onbekend");
        }
        return naam(voornamen, achternaam);
    }

    private static String naam(String voornamen, String achternaam) {
        return Stream.of(voornamen, achternaam)
                .filter(Objects::nonNull)
                .map(String::strip)
                .filter(naamdeel -> !naamdeel.isEmpty())
                .collect(Collectors.joining(" "));
    }
}
