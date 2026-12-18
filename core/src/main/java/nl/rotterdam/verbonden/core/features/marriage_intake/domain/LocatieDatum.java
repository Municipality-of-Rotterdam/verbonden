package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import java.time.LocalDate;

/**
 * Een dag van een locatie, bijvoorbeeld een dag waarop de locatie niet beschikbaar is.
 */
public record LocatieDatum(long locatieId, LocalDate datum) {
}
