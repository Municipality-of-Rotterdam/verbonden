package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Een medewerker probeert een ceremonie te plannen op een datum vóór vandaag. Vandaag mag wel, ook een tijd die al
 * voorbij is.
 */
public class AfspraakInVerledenException extends RuntimeException {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    public AfspraakInVerledenException(LocalDate datum, LocalDate vandaag) {
        super("Een ceremonie kan niet op " + datum.format(DATUM) + " worden gepland: die datum ligt vóór vandaag ("
                + vandaag.format(DATUM) + "). Kies vandaag of een latere datum.");
    }
}
