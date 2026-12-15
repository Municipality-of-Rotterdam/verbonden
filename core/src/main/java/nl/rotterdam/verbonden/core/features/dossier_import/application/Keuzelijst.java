package nl.rotterdam.verbonden.core.features.dossier_import.application;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * Een lijst met toegestane waarden, op het tabblad Keuzelijsten van de template. Bij een vaste lijst is de waarde de
 * code in Verbonden; huwelijkstypen, locaties en trouwboekjes staan er met hun naam uit beheer.
 */
enum Keuzelijst {
    REGISTRATIETYPE("Registratietype", waarden(RegistratieType.values(), RegistratieType::getLabel)),
    HUWELIJKSTYPE("Huwelijkstype", null),
    TAAL("Taal", waarden(CeremonieTaal.values(), CeremonieTaal::getLabel)),
    STATUS("Status", waarden(DossierStatus.values(), DossierStatus::getLabel)),
    LOCATIE("Locatie", null),
    TROUWBOEKJE("Trouwboekje", null),
    JA_NEE("JaNee", List.of(new Waarde("Ja", "Ja"), new Waarde("Nee", "Nee")));

    /**
     * Een toegestane waarde, met een omschrijving voor wie de lijst leest.
     */
    record Waarde(String waarde, String omschrijving) {
    }

    private final String naam;
    private final List<Waarde> vasteWaarden;

    Keuzelijst(String naam, List<Waarde> vasteWaarden) {
        this.naam = naam;
        this.vasteWaarden = vasteWaarden;
    }

    /**
     * De naam van de lijst: de kop op het tabblad Keuzelijsten en, met {@code lijst_} ervoor, de naam van het bereik
     * waar de uitklaplijsten naar verwijzen.
     */
    String naam() {
        return naam;
    }

    /**
     * De waarden van een vaste lijst; {@code null} als de waarden uit beheer komen.
     */
    List<Waarde> vasteWaarden() {
        return vasteWaarden;
    }

    private static <E extends Enum<E>> List<Waarde> waarden(E[] waarden, Function<E, String> label) {
        return Arrays.stream(waarden).map(waarde -> new Waarde(waarde.name(), label.apply(waarde))).toList();
    }
}
