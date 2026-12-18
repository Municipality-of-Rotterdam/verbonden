package nl.rotterdam.verbonden.core.features.dossier_import.application;

import nl.rotterdam.verbonden.core.domain.BuitenlandsPersoonsnummer;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.domain.Postcode;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeGetuigeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * De gegevens van één dossier in de vorm van het importbestand. Een rij wordt hierin omgezet om het dossier aan te
 * maken; een bestaand dossier ook, om het met de rij te vergelijken. Huwelijkstype, locatie en trouwboekje staan erin
 * met hun naam in Verbonden.
 *
 * @param partners  altijd twee: partner 2 is {@link ImportPartner#isLeeg() leeg} als die ontbreekt
 * @param getuigen  altijd {@link #MAX_GETUIGEN}, in volgorde; een ontbrekende getuige is {@code null}
 * @param notities  altijd {@link #MAX_NOTITIES}; een ontbrekende notitie is {@code null}
 */
record ImportDossier(
        String dossiernummer,
        RegistratieType registratieType,
        String huwelijkstype,
        CeremonieTaal taal,
        Integer aantalBezoekers,
        DossierStatus status,
        String behandelaar,
        LocalDateTime aangemaaktOp,
        LocalDateTime ingediendOp,
        String locatie,
        LocalDateTime datumTijdCeremonie,
        Integer duurInMinuten,
        boolean ringenUitwisselen,
        boolean muziek,
        String trouwboekje,
        boolean internationaleAkte,
        List<ImportPartner> partners,
        List<ImportGetuige> getuigen,
        List<String> notities
) {

    static final int MAX_GETUIGEN = 4;
    static final int MAX_NOTITIES = 2;

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd-MM-uuuu");

    /**
     * Wat opvalt maar de import niet tegenhoudt: een getuige die op de dag van de ceremonie jonger is dan
     * {@link ChangeGetuigeDto#MINIMUM_LEEFTIJD}. In beheer kan zo'n getuige niet worden opgeslagen; bij de import wordt
     * het dossier wel overgenomen en komt de waarschuwing als notitie bij het dossier. Zonder ceremoniedatum of
     * geboortedatum is er niets te controleren.
     */
    List<String> waarschuwingen() {
        if (datumTijdCeremonie == null) {
            return List.of();
        }
        LocalDate dag = datumTijdCeremonie.toLocalDate();
        List<String> waarschuwingen = new ArrayList<>();
        for (int i = 0; i < getuigen.size(); i++) {
            ImportGetuige getuige = getuigen.get(i);
            if (getuige != null && getuige.geboortedatum() != null
                    && Period.between(getuige.geboortedatum(), dag).getYears() < ChangeGetuigeDto.MINIMUM_LEEFTIJD) {
                waarschuwingen.add("Waarschuwing: getuige " + (i + 1) + " (" + getuige.volledigeNaam()
                        + ") is op de dag van de ceremonie (" + DATUM.format(dag) + ") jonger dan "
                        + ChangeGetuigeDto.MINIMUM_LEEFTIJD + " jaar.");
            }
        }
        return List.copyOf(waarschuwingen);
    }

    record ImportPartner(
            BurgerServiceNummer bsn,
            BuitenlandsPersoonsnummer buitenlandsPersoonsnummer,
            String voornamen,
            String achternaam,
            LocalDate geboortedatum,
            Telefoonnummer telefoonnummer,
            Emailadres emailadres
    ) {

        static final ImportPartner LEEG = new ImportPartner(null, null, null, null, null, null, null);

        boolean isLeeg() {
            return equals(LEEG);
        }
    }

    record ImportGetuige(
            String volledigeNaam,
            String voornamen,
            String achternaam,
            LocalDate geboortedatum,
            BurgerServiceNummer bsn,
            Postcode postcode,
            String woonplaats,
            String land
    ) {
    }
}
