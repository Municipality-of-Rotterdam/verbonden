package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import java.util.Arrays;

/**
 * De tabs van de detailpagina van een dossier. De gekozen tab staat in de URL ({@code ?tab=bestanden}), zodat de
 * medewerker na bijvoorbeeld het uploaden van een bestand of het wijzigen van de getuigen op dezelfde tab terugkomt.
 */
enum DossierTab {

    CEREMONIE("ceremonie", "Ceremonie en datum/tijd"),
    PARTNERS("partners", "Partners"),
    GETUIGEN("getuigen", "Getuigen"),
    KOSTEN("kosten", "Extra's en kosten"),
    BESTANDEN("bestanden", "Bestanden"),
    COMMUNICATIE("communicatie", "Communicatie"),
    NOTITIES("notities", "Notities");

    private final String parameterwaarde;
    private final String label;

    DossierTab(String parameterwaarde, String label) {
        this.parameterwaarde = parameterwaarde;
        this.label = label;
    }

    String getParameterwaarde() {
        return parameterwaarde;
    }

    String getLabel() {
        return label;
    }

    /** De tab bij een waarde uit de URL; zonder of bij een onbekende waarde de eerste tab. */
    static DossierTab vanParameterwaarde(String waarde) {
        return Arrays.stream(values())
                .filter(tab -> tab.parameterwaarde.equals(waarde))
                .findFirst()
                .orElse(CEREMONIE);
    }
}
