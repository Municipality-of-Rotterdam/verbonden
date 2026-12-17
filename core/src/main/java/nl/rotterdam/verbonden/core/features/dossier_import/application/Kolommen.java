package nl.rotterdam.verbonden.core.features.dossier_import.application;

import nl.rotterdam.verbonden.core.features.dossier_import.application.ImportDossier.ImportGetuige;
import nl.rotterdam.verbonden.core.features.dossier_import.application.ImportDossier.ImportPartner;
import nl.rotterdam.verbonden.core.features.dossier_import.application.Kolom.Formaat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Alle kolommen van het importbestand, in de volgorde van de template. De koppen gebruiken de termen van Verbonden.
 */
final class Kolommen {

    static final Kolom DOSSIERNUMMER = new Kolom("Dossiernummer", Formaat.TEKST, true, null,
            "Het nummer van het dossier in het oude systeem, maximaal 50 tekens. Bestaat het al in Verbonden, dan "
                    + "wordt de rij niet verwerkt.",
            ImportDossier::dossiernummer);
    static final Kolom REGISTRATIETYPE = new Kolom("Registratietype", Formaat.KEUZE, true, Keuzelijst.REGISTRATIETYPE,
            "Huwelijk of geregistreerd partnerschap.", ImportDossier::registratieType);
    static final Kolom HUWELIJKSTYPE = new Kolom("Huwelijkstype", Formaat.KEUZE, true, Keuzelijst.HUWELIJKSTYPE,
            "De naam van het huwelijkstype, zoals in beheer onder Huwelijkstypen.", ImportDossier::huwelijkstype);
    static final Kolom TAAL = new Kolom("Taal", Formaat.KEUZE, false, Keuzelijst.TAAL,
            "De taal van de ceremonie.", ImportDossier::taal);
    static final Kolom AANTAL_BEZOEKERS = new Kolom("Aantal bezoekers", Formaat.GETAL, false, null,
            "Moet passen bij het minimum en maximum van de ceremonie van het huwelijkstype.",
            ImportDossier::aantalBezoekers);
    static final Kolom STATUS = new Kolom("Status", Formaat.KEUZE, true, Keuzelijst.STATUS,
            "De status van het dossier. Een dossier dat is toegewezen en nog in behandeling is (Toegewezen tot en "
                    + "met Akte passeren) heeft een behandelaar.", ImportDossier::status);
    static final Kolom BEHANDELAAR = new Kolom("Behandelaar", Formaat.TEKST, false, null,
            "De medewerker die het dossier behandelt, zoals bij Toewijzen in Verbonden, maximaal 255 tekens. "
                    + "Verplicht bij de statussen Toegewezen tot en met Akte passeren, niet toegestaan bij Concept en "
                    + "Ingediend, en niet verplicht bij Akte gepasseerd en Geannuleerd.",
            ImportDossier::behandelaar);
    static final Kolom AANGEMAAKT_OP = new Kolom("Aangemaakt op", Formaat.DATUM_TIJD, true, null,
            "Wanneer het dossier in het oude systeem is aangemaakt.", ImportDossier::aangemaaktOp);
    static final Kolom INGEDIEND_OP = new Kolom("Ingediend op", Formaat.DATUM_TIJD, false, null,
            "Wanneer de aanvraag is ingediend. Verplicht vanaf de status Ingediend, niet verplicht bij Concept en "
                    + "Geannuleerd.", ImportDossier::ingediendOp);
    static final Kolom LOCATIE = new Kolom("Locatie", Formaat.KEUZE, false, Keuzelijst.LOCATIE,
            "De naam van de trouwlocatie, zoals in beheer onder Locaties. Verplicht als er een datum en tijd van de "
                    + "ceremonie is. Een vrije locatie kan nog niet worden geïmporteerd.",
            ImportDossier::locatie);
    static final Kolom DATUM_TIJD_CEREMONIE = new Kolom("Datum en tijd ceremonie", Formaat.DATUM_TIJD, false, null,
            "Wanneer de ceremonie begint. Verbonden controleert niet of dit tijdstip in een beschikbaarheid valt.",
            ImportDossier::datumTijdCeremonie);
    static final Kolom DUUR_IN_MINUTEN = new Kolom("Duur in minuten", Formaat.GETAL, false, null,
            "Hoe lang de ceremonie duurt. Verplicht als er een datum en tijd van de ceremonie is.",
            ImportDossier::duurInMinuten);
    static final Kolom RINGEN_UITWISSELEN = new Kolom("Ringen uitwisselen", Formaat.JA_NEE, false, Keuzelijst.JA_NEE,
            "Of het paar ringen uitwisselt.", ImportDossier::ringenUitwisselen);
    static final Kolom MUZIEK = new Kolom("Muziek", Formaat.JA_NEE, false, Keuzelijst.JA_NEE,
            "Of er muziek is. Kan alleen bij een grote ceremonie.", ImportDossier::muziek);
    static final Kolom TROUWBOEKJE = new Kolom("Trouwboekje", Formaat.KEUZE, false, Keuzelijst.TROUWBOEKJE,
            "De naam van het trouwboekje, zoals in beheer onder Trouwboekjes. Leeg is geen trouwboekje.",
            ImportDossier::trouwboekje);
    static final Kolom INTERNATIONALE_AKTE = new Kolom("Internationale akte", Formaat.JA_NEE, false,
            Keuzelijst.JA_NEE, "Of het paar een internationale akte wil. Kan alleen bij een huwelijk.",
            ImportDossier::internationaleAkte);

    /**
     * De kolommen van één partner.
     */
    record PartnerKolommen(Kolom bsn, Kolom buitenlandsPersoonsnummer, Kolom voornamen, Kolom achternaam,
                           Kolom geboortedatum, Kolom telefoonnummer, Kolom emailadres) {

        List<Kolom> alle() {
            return List.of(bsn, buitenlandsPersoonsnummer, voornamen, achternaam, geboortedatum, telefoonnummer,
                    emailadres);
        }
    }

    /**
     * De kolommen van één getuige.
     */
    record GetuigeKolommen(Kolom volledigeNaam, Kolom voornamen, Kolom achternaam, Kolom geboortedatum, Kolom bsn,
                           Kolom postcode, Kolom woonplaats, Kolom land) {

        List<Kolom> alle() {
            return List.of(volledigeNaam, voornamen, achternaam, geboortedatum, bsn, postcode, woonplaats, land);
        }
    }

    static final List<PartnerKolommen> PARTNERS = List.of(partner(1), partner(2));

    static final List<GetuigeKolommen> GETUIGEN = getuigen();

    static final List<Kolom> NOTITIES = notities();

    static final List<Kolom> ALLE = alle();

    private Kolommen() {
    }

    private static PartnerKolommen partner(int nummer) {
        String p = "Partner " + nummer + " ";
        Function<ImportDossier, ImportPartner> partner = dossier -> dossier.partners().get(nummer - 1);
        String bsnUitleg = nummer == 1
                ? "Het BSN van partner 1. Verplicht."
                : "Het BSN van partner 2. Vul óf het BSN óf het buitenlands persoonsnummer in. Laat alle kolommen "
                        + "van partner 2 leeg als er nog geen partner 2 is.";
        return new PartnerKolommen(
                new Kolom(p + "BSN", Formaat.TEKST, nummer == 1, null, bsnUitleg,
                        partnerVeld(partner, ImportPartner::bsn)),
                new Kolom(p + "buitenlands persoonsnummer", Formaat.TEKST, false, null,
                        nummer == 1 ? "Kan niet bij partner 1: die heeft altijd een BSN."
                                : "Voor een partner zonder BSN, maximaal 50 tekens.",
                        partnerVeld(partner, ImportPartner::buitenlandsPersoonsnummer)),
                new Kolom(p + "voornamen", Formaat.TEKST, false, null,
                        "Bij een partner met BSN komt de naam in Verbonden uit de BRP.",
                        partnerVeld(partner, ImportPartner::voornamen)),
                new Kolom(p + "achternaam", Formaat.TEKST, false, null,
                        "Bij een partner met BSN komt de naam in Verbonden uit de BRP.",
                        partnerVeld(partner, ImportPartner::achternaam)),
                new Kolom(p + "geboortedatum", Formaat.DATUM, false, null, "",
                        partnerVeld(partner, ImportPartner::geboortedatum)),
                new Kolom(p + "telefoonnummer", Formaat.TEKST, false, null,
                        "Een Nederlands of internationaal nummer, bijvoorbeeld 0612345678 of +32470123456.",
                        partnerVeld(partner, ImportPartner::telefoonnummer)),
                new Kolom(p + "e-mailadres", Formaat.TEKST, false, null, "",
                        partnerVeld(partner, ImportPartner::emailadres)));
    }

    private static List<GetuigeKolommen> getuigen() {
        List<GetuigeKolommen> getuigen = new ArrayList<>();
        for (int nummer = 1; nummer <= ImportDossier.MAX_GETUIGEN; nummer++) {
            String g = "Getuige " + nummer + " ";
            int index = nummer - 1;
            Function<ImportDossier, ImportGetuige> getuige = dossier -> dossier.getuigen().get(index);
            getuigen.add(new GetuigeKolommen(
                    new Kolom(g + "volledige naam", Formaat.TEKST, false, null,
                            "Verplicht als er iets van deze getuige is ingevuld. De andere kolommen van de getuige "
                                    + "zijn niet verplicht.",
                            getuigeVeld(getuige, ImportGetuige::volledigeNaam)),
                    new Kolom(g + "voornamen", Formaat.TEKST, false, null, "",
                            getuigeVeld(getuige, ImportGetuige::voornamen)),
                    new Kolom(g + "achternaam", Formaat.TEKST, false, null, "",
                            getuigeVeld(getuige, ImportGetuige::achternaam)),
                    new Kolom(g + "geboortedatum", Formaat.DATUM, false, null,
                            "Is de getuige op de dag van de ceremonie jonger dan 18, dan wordt het dossier wel "
                                    + "geïmporteerd, met een waarschuwing in de notities.",
                            getuigeVeld(getuige, ImportGetuige::geboortedatum)),
                    new Kolom(g + "BSN", Formaat.TEKST, false, null, "",
                            getuigeVeld(getuige, ImportGetuige::bsn)),
                    new Kolom(g + "postcode", Formaat.TEKST, false, null, "",
                            getuigeVeld(getuige, ImportGetuige::postcode)),
                    new Kolom(g + "woonplaats", Formaat.TEKST, false, null, "",
                            getuigeVeld(getuige, ImportGetuige::woonplaats)),
                    new Kolom(g + "land", Formaat.TEKST, false, null, "",
                            getuigeVeld(getuige, ImportGetuige::land))));
        }
        return List.copyOf(getuigen);
    }

    private static Function<ImportDossier, Object> partnerVeld(Function<ImportDossier, ImportPartner> partner,
                                                               Function<ImportPartner, Object> veld) {
        return dossier -> veld.apply(partner.apply(dossier));
    }

    private static Function<ImportDossier, Object> getuigeVeld(Function<ImportDossier, ImportGetuige> getuige,
                                                               Function<ImportGetuige, Object> veld) {
        return dossier -> {
            ImportGetuige g = getuige.apply(dossier);
            return g == null ? null : veld.apply(g);
        };
    }

    private static List<Kolom> notities() {
        List<Kolom> notities = new ArrayList<>();
        for (int nummer = 1; nummer <= ImportDossier.MAX_NOTITIES; nummer++) {
            int index = nummer - 1;
            notities.add(new Kolom("Notitie " + nummer, Formaat.TEKST, false, null,
                    "Wordt een notitie bij het dossier. Leeg is geen notitie.",
                    dossier -> dossier.notities().get(index)));
        }
        return List.copyOf(notities);
    }

    private static List<Kolom> alle() {
        List<Kolom> alle = new ArrayList<>(List.of(DOSSIERNUMMER, REGISTRATIETYPE, HUWELIJKSTYPE, TAAL,
                AANTAL_BEZOEKERS, STATUS, BEHANDELAAR, AANGEMAAKT_OP, INGEDIEND_OP, LOCATIE, DATUM_TIJD_CEREMONIE,
                DUUR_IN_MINUTEN, RINGEN_UITWISSELEN, MUZIEK, TROUWBOEKJE, INTERNATIONALE_AKTE));
        PARTNERS.forEach(partner -> alle.addAll(partner.alle()));
        GETUIGEN.forEach(getuige -> alle.addAll(getuige.alle()));
        alle.addAll(NOTITIES);
        return List.copyOf(alle);
    }
}
