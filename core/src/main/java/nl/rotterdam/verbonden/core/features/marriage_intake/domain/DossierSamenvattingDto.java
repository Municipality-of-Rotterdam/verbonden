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
        /* Wat een medewerker bij het concept heeft toegevoegd; het paar betaalt het mee met de aanvraag. */
        List<SidebarExtraItemDto> maatwerk,
        boolean extrasDoorlopen,
        int aantalGekozenAchternamen,
        boolean partnerGekoppeld,
        /* Wat ceremonie, locatie en extra's kosten, zonder het maatwerk. */
        Bedrag totalPrijs,
        DossierStatus status,
        LocalDateTime ingediendOp,
        List<OntbrekendOnderdeel> ontbrekendeOnderdelen
) implements Serializable {

    public boolean compleet() {
        return ontbrekendeOnderdelen.isEmpty();
    }

    /** Wat het paar voor de aanvraag betaalt: de totaalprijs plus het maatwerk. */
    public Bedrag totaalMetMaatwerk() {
        return maatwerk.stream()
                .map(SidebarExtraItemDto::prijs)
                .reduce(totalPrijs, (som, prijs) -> som == null ? prijs : som.plus(prijs));
    }

    /**
     * Of er al een datum, getuigen, een aantal mensen of extra's zijn ingevuld. Die vervallen wanneer de burger een
     * andere ceremonie kiest.
     */
    public boolean heeftKeuzesDieBijDeCeremonieHoren() {
        return datumTijdHuwelijk != null || getuigenBevestigd || getuigenGedeeltelijkIngevuld
                || aantalBezoekers != null || extrasDoorlopen || !extras.isEmpty();
    }
}
