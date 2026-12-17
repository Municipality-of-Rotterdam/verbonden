package nl.rotterdam.verbonden.core.features.dossier_import.application;

import java.util.Locale;
import java.util.function.Function;

/**
 * Een kolom van het tabblad Dossiers in het importbestand.
 *
 * @param kop        de kolomkop in rij 1
 * @param verplicht  of elke rij een waarde moet hebben; een verplichte kolom moet ook in het bestand staan
 * @param keuzelijst de lijst met toegestane waarden, of {@code null}
 * @param uitleg     de uitleg op het tabblad Uitleg
 * @param waarde     de waarde van deze kolom in een dossier, om een rij met een bestaand dossier te vergelijken
 */
record Kolom(
        String kop,
        Formaat formaat,
        boolean verplicht,
        Keuzelijst keuzelijst,
        String uitleg,
        Function<ImportDossier, Object> waarde
) {

    enum Formaat {
        TEKST("Tekst"),
        GETAL("Geheel getal"),
        DATUM("Datum: dd-mm-jjjj"),
        DATUM_TIJD("Datum en tijd: dd-mm-jjjj uu:mm, of met tijdzone: jjjj-mm-dd uu:mm:ss +01:00"),
        JA_NEE("Ja of Nee; leeg is Nee"),
        KEUZE("Een waarde uit de keuzelijst");

        private final String omschrijving;

        Formaat(String omschrijving) {
            this.omschrijving = omschrijving;
        }

        String omschrijving() {
            return omschrijving;
        }
    }

    /**
     * De kop zonder hoofdletters, spaties en leestekens, zodat {@code Notitie_1}, {@code notitie 1} en
     * {@code Notitie 1} dezelfde kolom zijn.
     */
    static String sleutel(String kop) {
        return kop.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
