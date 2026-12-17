package nl.rotterdam.verbonden.core.features.dossier_import.application;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.Behandelaar;
import nl.rotterdam.verbonden.core.domain.BuitenlandsPersoonsnummer;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.domain.Postcode;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.dossier_import.application.ImportDossier.ImportGetuige;
import nl.rotterdam.verbonden.core.features.dossier_import.application.ImportDossier.ImportPartner;
import nl.rotterdam.verbonden.core.features.dossier_import.application.Kolommen.GetuigeKolommen;
import nl.rotterdam.verbonden.core.features.dossier_import.application.Kolommen.PartnerKolommen;
import nl.rotterdam.verbonden.core.features.dossier_import.application.XlsxLezer.Celwaarde;
import nl.rotterdam.verbonden.core.features.dossier_import.application.XlsxLezer.GelezenRij;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Zet een gelezen rij om in een {@link ImportDossier} en verzamelt alle fouten in de rij, zodat de gebruiker ze in
 * één keer kan verbeteren.
 */
final class RijOmzetter {

    static final int MAX_LENGTE_DOSSIERNUMMER = 50;
    static final int MAX_LENGTE_TEKST = 255;
    static final int MAX_LENGTE_NOTITIE = 10_000;
    static final String NOTITIE_VOORVOEGSEL = "(Geïmporteerd via bulk-import) ";

    // STRICT: anders maakt Java van 31-02 stilletjes 28-02.
    private static final List<DateTimeFormatter> DATUM_FORMATEN = formaten("d-M-uuuu", "uuuu-M-d");
    private static final List<DateTimeFormatter> DATUM_TIJD_FORMATEN = formaten("d-M-uuuu H:mm", "d-M-uuuu H:mm:ss",
            "uuuu-M-d H:mm", "uuuu-M-d H:mm:ss", "uuuu-M-d'T'H:mm", "uuuu-M-d'T'H:mm:ss");

    /**
     * Datum en tijd zoals een database ze exporteert, met of zonder tijdzone:
     * {@code 2026-10-26 11:20:00.0000000 +01:00}. Seconden, fracties van seconden en de spatie voor de tijdzone
     * zijn optioneel; {@code Z} is UTC.
     */
    private static final List<DateTimeFormatter> ISO_DATUM_TIJD_FORMATEN =
            List.of(isoDatumTijd(' '), isoDatumTijd('T'));

    /**
     * Verbonden slaat lokale Nederlandse tijd op. Een tijd met een tijdzone rekenen we daarnaar om, met zomer- en
     * wintertijd: dat kan Excel niet.
     */
    static final ZoneId NEDERLANDSE_TIJD = ZoneId.of("Europe/Amsterdam");

    /**
     * Een dossier met een van deze statussen is toegewezen en nog niet afgerond: iemand moet het verder behandelen.
     * Akte gepasseerd en Geannuleerd zijn afgerond; die mogen zonder behandelaar.
     */
    private static final Set<DossierStatus> MET_BEHANDELAAR = EnumSet.of(DossierStatus.TOEGEWEZEN,
            DossierStatus.IN_BEHANDELING, DossierStatus.WACHT_OP_AANVULLING, DossierStatus.WACHT_OP_BETALING,
            DossierStatus.WACHT_OP_CEREMONIE, DossierStatus.AKTE_PASSEREN);

    /**
     * Een dossier met een van deze statussen is nog niet toegewezen.
     */
    private static final Set<DossierStatus> ZONDER_BEHANDELAAR = EnumSet.of(DossierStatus.CONCEPT,
            DossierStatus.INGEDIEND);

    /**
     * Een dossier met een van deze statussen is ingediend. Een geannuleerd dossier kan ook een geannuleerd concept
     * zijn; dat mag zonder datum.
     */
    private static final Set<DossierStatus> MET_INGEDIEND_OP = EnumSet.complementOf(
            EnumSet.of(DossierStatus.CONCEPT, DossierStatus.GEANNULEERD));

    private static final Set<String> JA = Set.of("ja", "j", "waar", "true", "yes", "y", "1");
    private static final Set<String> NEE = Set.of("nee", "n", "onwaar", "false", "no", "0");

    /**
     * De huwelijkstypen, locaties en trouwboekjes in beheer, op naam zonder hoofdletters.
     *
     * @param huwelijkstypen de ceremonie per huwelijkstype
     * @param locaties       de naam in beheer per locatie
     * @param vrijeLocaties  de namen van locaties die een vrije locatie zijn, zonder hoofdletters
     * @param trouwboekjes   de naam in beheer per trouwboekje
     */
    record Beheerwaarden(Map<String, Huwelijkstype> huwelijkstypen, Map<String, String> locaties,
                         Set<String> vrijeLocaties, Map<String, String> trouwboekjes) {

        record Huwelijkstype(String titel, CeremonieSoort soort) {
        }
    }

    /**
     * De omgezette rij: een dossier, of de fouten die dat verhinderden.
     */
    record Omgezet(ImportDossier dossier, List<String> fouten) {
    }

    private final Beheerwaarden beheerwaarden;
    private final GelezenRij rij;
    private final List<String> fouten = new ArrayList<>();

    private RijOmzetter(Beheerwaarden beheerwaarden, GelezenRij rij) {
        this.beheerwaarden = beheerwaarden;
        this.rij = rij;
    }

    static Omgezet zetOm(Beheerwaarden beheerwaarden, GelezenRij rij) {
        return new RijOmzetter(beheerwaarden, rij).zetOm();
    }

    private Omgezet zetOm() {
        String dossiernummer = tekst(Kolommen.DOSSIERNUMMER, MAX_LENGTE_DOSSIERNUMMER);
        RegistratieType registratieType = keuze(Kolommen.REGISTRATIETYPE, RegistratieType.values(),
                RegistratieType::getLabel);
        Beheerwaarden.Huwelijkstype huwelijkstype = beheerwaarde(Kolommen.HUWELIJKSTYPE,
                beheerwaarden.huwelijkstypen(), "huwelijkstype");
        CeremonieTaal taal = keuze(Kolommen.TAAL, CeremonieTaal.values(), CeremonieTaal::getLabel);
        Integer aantalBezoekers = getal(Kolommen.AANTAL_BEZOEKERS);
        DossierStatus status = keuze(Kolommen.STATUS, DossierStatus.values(), DossierStatus::getLabel);
        String behandelaar = Behandelaar.normaliseer(tekst(Kolommen.BEHANDELAAR, MAX_LENGTE_TEKST));
        LocalDateTime aangemaaktOp = datumTijd(Kolommen.AANGEMAAKT_OP);
        LocalDateTime ingediendOp = datumTijd(Kolommen.INGEDIEND_OP);
        String locatie = beheerwaarde(Kolommen.LOCATIE, beheerwaarden.locaties(), "trouwlocatie");
        LocalDateTime datumTijdCeremonie = datumTijd(Kolommen.DATUM_TIJD_CEREMONIE);
        Integer duurInMinuten = getal(Kolommen.DUUR_IN_MINUTEN);
        boolean ringenUitwisselen = jaNee(Kolommen.RINGEN_UITWISSELEN);
        boolean muziek = jaNee(Kolommen.MUZIEK);
        String trouwboekje = beheerwaarde(Kolommen.TROUWBOEKJE, beheerwaarden.trouwboekjes(), "trouwboekje");
        boolean internationaleAkte = jaNee(Kolommen.INTERNATIONALE_AKTE);
        List<ImportPartner> partners = Kolommen.PARTNERS.stream().map(this::partner).toList();
        List<ImportGetuige> getuigen = Kolommen.GETUIGEN.stream().map(this::getuige).toList();
        List<String> notities = Kolommen.NOTITIES.stream()
                .map(kolom -> tekst(kolom, MAX_LENGTE_NOTITIE - NOTITIE_VOORVOEGSEL.length()))
                .toList();

        if (huwelijkstype != null && aantalBezoekers != null) {
            CeremonieSoort soort = huwelijkstype.soort();
            if (aantalBezoekers < soort.getMinAantalBezoekers() || aantalBezoekers > soort.getMaxAantalBezoekers()) {
                fout(Kolommen.AANTAL_BEZOEKERS, "moet bij huwelijkstype '" + huwelijkstype.titel() + "' tussen "
                        + soort.getMinAantalBezoekers() + " en " + soort.getMaxAantalBezoekers() + " liggen");
            }
        }
        if (huwelijkstype != null && muziek && huwelijkstype.soort() != CeremonieSoort.GROOT) {
            fout(Kolommen.MUZIEK, "kan alleen bij een grote ceremonie");
        }
        if (registratieType == RegistratieType.GEREGISTREERD_PARTNERSCHAP && internationaleAkte) {
            fout(Kolommen.INTERNATIONALE_AKTE, "kan alleen bij een huwelijk");
        }
        if (status != null && behandelaar == null && MET_BEHANDELAAR.contains(status)
                && heeftGeenFout(Kolommen.BEHANDELAAR)) {
            fout(Kolommen.BEHANDELAAR, "is verplicht bij status " + status.getLabel());
        } else if (behandelaar != null && ZONDER_BEHANDELAAR.contains(status)) {
            fout(Kolommen.BEHANDELAAR, "kan niet bij status " + status.getLabel()
                    + ": het dossier is nog niet toegewezen");
        }
        if (status != null && ingediendOp == null && MET_INGEDIEND_OP.contains(status)
                && heeftGeenFout(Kolommen.INGEDIEND_OP)) {
            fout(Kolommen.INGEDIEND_OP, "is verplicht bij status " + status.getLabel());
        }
        if (locatie != null && beheerwaarden.vrijeLocaties().contains(locatie.toLowerCase(Locale.ROOT))) {
            fout(Kolommen.LOCATIE, "een vrije locatie kan nog niet worden geïmporteerd");
        }
        if (datumTijdCeremonie != null) {
            if (locatie == null && heeftGeenFout(Kolommen.LOCATIE)) {
                fout(Kolommen.LOCATIE, "is verplicht als er een datum en tijd van de ceremonie is");
            }
            if (duurInMinuten == null && heeftGeenFout(Kolommen.DUUR_IN_MINUTEN)) {
                fout(Kolommen.DUUR_IN_MINUTEN, "is verplicht als er een datum en tijd van de ceremonie is");
            }
        } else if (duurInMinuten != null && heeftGeenFout(Kolommen.DATUM_TIJD_CEREMONIE)) {
            fout(Kolommen.DATUM_TIJD_CEREMONIE, "is verplicht als er een duur is");
        }
        if (datumTijdCeremonie != null && duurInMinuten != null) {
            if (duurInMinuten <= 0) {
                fout(Kolommen.DUUR_IN_MINUTEN, "moet groter dan 0 zijn");
            } else if (!datumTijdCeremonie.plusMinutes(duurInMinuten).toLocalDate()
                    .equals(datumTijdCeremonie.toLocalDate())) {
                fout(Kolommen.DUUR_IN_MINUTEN, "de ceremonie moet op dezelfde dag eindigen");
            }
        }

        if (!fouten.isEmpty()) {
            return new Omgezet(null, List.copyOf(fouten));
        }
        return new Omgezet(new ImportDossier(dossiernummer, registratieType,
                huwelijkstype.titel(), taal, aantalBezoekers, status, behandelaar, aangemaaktOp, ingediendOp, locatie,
                datumTijdCeremonie, duurInMinuten, ringenUitwisselen, muziek, trouwboekje, internationaleAkte,
                partners, getuigen, notities), List.of());
    }

    private ImportPartner partner(PartnerKolommen kolommen) {
        boolean eerste = kolommen == Kolommen.PARTNERS.getFirst();
        BurgerServiceNummer bsn = waarde(kolommen.bsn(), BurgerServiceNummer::new, "is geen geldig BSN");
        BuitenlandsPersoonsnummer persoonsnummer = waarde(kolommen.buitenlandsPersoonsnummer(),
                BuitenlandsPersoonsnummer::new, "is geen geldig buitenlands persoonsnummer");
        ImportPartner partner = new ImportPartner(bsn, persoonsnummer,
                tekst(kolommen.voornamen(), MAX_LENGTE_TEKST),
                tekst(kolommen.achternaam(), MAX_LENGTE_TEKST),
                datum(kolommen.geboortedatum()),
                waarde(kolommen.telefoonnummer(), Telefoonnummer::new, "is geen geldig telefoonnummer"),
                waarde(kolommen.emailadres(), Emailadres::new, "is geen geldig e-mailadres"));
        if (eerste && persoonsnummer != null) {
            fout(kolommen.buitenlandsPersoonsnummer(), "kan niet bij partner 1: die heeft altijd een BSN");
        }
        boolean ingevuld = kolommen.alle().stream().anyMatch(rij.waarden()::containsKey);
        if (!eerste && ingevuld && (bsn == null) == (persoonsnummer == null)
                && heeftGeenFout(kolommen.bsn()) && heeftGeenFout(kolommen.buitenlandsPersoonsnummer())) {
            fout(kolommen.bsn(), "vul óf het BSN óf het buitenlands persoonsnummer van partner 2 in");
        }
        return partner;
    }

    private ImportGetuige getuige(GetuigeKolommen kolommen) {
        boolean ingevuld = kolommen.alle().stream().anyMatch(rij.waarden()::containsKey);
        if (!ingevuld) {
            return null;
        }
        String volledigeNaam = tekst(kolommen.volledigeNaam(), MAX_LENGTE_TEKST);
        if (volledigeNaam == null && heeftGeenFout(kolommen.volledigeNaam())) {
            fout(kolommen.volledigeNaam(), "is verplicht als er iets van deze getuige is ingevuld");
        }
        return new ImportGetuige(volledigeNaam,
                tekst(kolommen.voornamen(), MAX_LENGTE_TEKST),
                tekst(kolommen.achternaam(), MAX_LENGTE_TEKST),
                datum(kolommen.geboortedatum()),
                waarde(kolommen.bsn(), BurgerServiceNummer::new, "is geen geldig BSN"),
                waarde(kolommen.postcode(), Postcode::new, "is geen geldige postcode"),
                tekst(kolommen.woonplaats(), MAX_LENGTE_TEKST),
                tekst(kolommen.land(), MAX_LENGTE_TEKST));
    }

    /**
     * De cel als tekst, of {@code null} als die leeg is. Een lege verplichte cel en een formulefout zijn fouten.
     */
    private String tekst(Kolom kolom, int maxLengte) {
        Celwaarde cel = rij.waarden().get(kolom);
        if (cel == null) {
            if (kolom.verplicht()) {
                fout(kolom, "is verplicht");
            }
            return null;
        }
        if (cel.formuleFout() != null) {
            fout(kolom, "de formule geeft de fout " + cel.formuleFout());
            return null;
        }
        if (cel.tekst().length() > maxLengte) {
            fout(kolom, "mag maximaal " + maxLengte + " tekens zijn");
            return null;
        }
        return cel.tekst();
    }

    private <T> T waarde(Kolom kolom, Function<String, T> maak, String melding) {
        String tekst = tekst(kolom, MAX_LENGTE_TEKST);
        if (tekst == null) {
            return null;
        }
        try {
            return maak.apply(tekst);
        } catch (RuntimeException e) {
            fout(kolom, "'" + tekst + "' " + melding);
            return null;
        }
    }

    private <E extends Enum<E>> E keuze(Kolom kolom, E[] waarden, Function<E, String> label) {
        String tekst = tekst(kolom, MAX_LENGTE_TEKST);
        if (tekst == null) {
            return null;
        }
        for (E waarde : waarden) {
            if (waarde.name().equalsIgnoreCase(tekst) || label.apply(waarde).equalsIgnoreCase(tekst)) {
                return waarde;
            }
        }
        fout(kolom, "'" + tekst + "' staat niet in de keuzelijst " + kolom.keuzelijst().naam());
        return null;
    }

    private <T> T beheerwaarde(Kolom kolom, Map<String, T> waarden, String soort) {
        String tekst = tekst(kolom, MAX_LENGTE_TEKST);
        if (tekst == null) {
            return null;
        }
        T waarde = waarden.get(tekst.toLowerCase(Locale.ROOT));
        if (waarde == null) {
            fout(kolom, "'" + tekst + "' bestaat niet als " + soort + " in Verbonden");
        }
        return waarde;
    }

    private Integer getal(Kolom kolom) {
        String tekst = tekst(kolom, MAX_LENGTE_TEKST);
        if (tekst == null) {
            return null;
        }
        try {
            return Integer.valueOf(tekst);
        } catch (NumberFormatException e) {
            fout(kolom, "'" + tekst + "' is geen geheel getal");
            return null;
        }
    }

    private boolean jaNee(Kolom kolom) {
        String tekst = tekst(kolom, MAX_LENGTE_TEKST);
        if (tekst == null) {
            return false;
        }
        String sleutel = tekst.toLowerCase(Locale.ROOT);
        if (JA.contains(sleutel)) {
            return true;
        }
        if (!NEE.contains(sleutel)) {
            fout(kolom, "'" + tekst + "' is geen Ja of Nee");
        }
        return false;
    }

    private LocalDate datum(Kolom kolom) {
        Celwaarde cel = rij.waarden().get(kolom);
        if (cel != null && cel.getal() != null) {
            return cel.alsDatumTijd().toLocalDate();
        }
        String tekst = tekst(kolom, MAX_LENGTE_TEKST);
        if (tekst == null) {
            return null;
        }
        for (DateTimeFormatter formaat : DATUM_FORMATEN) {
            try {
                return LocalDate.parse(tekst, formaat);
            } catch (DateTimeParseException e) {
                // probeer het volgende formaat
            }
        }
        fout(kolom, "'" + tekst + "' is geen datum (dd-mm-jjjj)");
        return null;
    }

    private LocalDateTime datumTijd(Kolom kolom) {
        Celwaarde cel = rij.waarden().get(kolom);
        if (cel != null && cel.getal() != null) {
            return cel.alsDatumTijd().withSecond(0).withNano(0);
        }
        String tekst = tekst(kolom, MAX_LENGTE_TEKST);
        if (tekst == null) {
            return null;
        }
        for (DateTimeFormatter formaat : DATUM_TIJD_FORMATEN) {
            try {
                return LocalDateTime.parse(tekst, formaat).withSecond(0);
            } catch (DateTimeParseException e) {
                // probeer het volgende formaat
            }
        }
        for (DateTimeFormatter formaat : ISO_DATUM_TIJD_FORMATEN) {
            try {
                TemporalAccessor gelezen = formaat.parse(tekst);
                LocalDateTime lokaal = gelezen.isSupported(ChronoField.OFFSET_SECONDS)
                        ? OffsetDateTime.from(gelezen).atZoneSameInstant(NEDERLANDSE_TIJD).toLocalDateTime()
                        : LocalDateTime.from(gelezen);
                return lokaal.withSecond(0).withNano(0);
            } catch (DateTimeParseException e) {
                // probeer het volgende formaat
            }
        }
        fout(kolom, "'" + tekst + "' is geen datum en tijd (dd-mm-jjjj uu:mm, of jjjj-mm-dd uu:mm:ss +01:00)");
        return null;
    }

    private static DateTimeFormatter isoDatumTijd(char scheiding) {
        return new DateTimeFormatterBuilder()
                .appendPattern("uuuu-M-d")
                .appendLiteral(scheiding)
                .appendPattern("H:mm")
                .optionalStart().appendPattern(":ss")
                .optionalStart().appendFraction(ChronoField.NANO_OF_SECOND, 1, 9, true).optionalEnd()
                .optionalEnd()
                .optionalStart().optionalStart().appendLiteral(' ').optionalEnd().appendOffset("+HH:MM", "Z")
                .optionalEnd()
                .toFormatter()
                .withResolverStyle(ResolverStyle.STRICT);
    }

    private static List<DateTimeFormatter> formaten(String... patronen) {
        return Arrays.stream(patronen)
                .map(patroon -> DateTimeFormatter.ofPattern(patroon).withResolverStyle(ResolverStyle.STRICT))
                .toList();
    }

    private void fout(Kolom kolom, String melding) {
        fouten.add(kolom.kop() + ": " + melding);
    }

    private boolean heeftGeenFout(Kolom kolom) {
        return fouten.stream().noneMatch(fout -> fout.startsWith(kolom.kop() + ": "));
    }
}
