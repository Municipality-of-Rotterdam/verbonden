package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import nl.rotterdam.verbonden.core.domain.Bedrag;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record DossierSamenvattingDto(
        UUID id,
        RegistratieType registratieType,
        CeremonieTaal taal,
        Integer aantalBezoekers,
        CeremonieSoort ceremonieSoort,
        /* De titel van het gekozen huwelijkstype, zoals de burger die in de intake ziet. */
        String huwelijkstypeTitel,
        Bedrag prijs,
        LocalDateTime datumTijdHuwelijk,
        String huwelijksLocatie,
        Bedrag locatiePrijs,
        boolean gegevensBevestigd,
        boolean getuigenBevestigd,
        boolean getuigenGedeeltelijkIngevuld,
        List<SidebarExtraItemDto> extras,
        boolean extrasDoorlopen,
        int aantalGekozenAchternamen,
        boolean partnerGekoppeld,
        Bedrag totalPrijs,
        DossierStatus status,
        LocalDateTime ingediendOp,
        List<OntbrekendOnderdeel> ontbrekendeOnderdelen
) implements Serializable {

    public boolean compleet() {
        return ontbrekendeOnderdelen.isEmpty();
    }
}
