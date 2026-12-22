package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import nl.rotterdam.verbonden.core.domain.Bedrag;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Een beschikbaarheid van een locatie zoals de planning die nodig heeft.
 */
public record PlanningBeschikbaarheid(
        long locatieId,
        DayOfWeek dagVanDeWeek,
        LocalTime startTijd,
        LocalTime eindTijd,
        int duurInMinuten,
        Bedrag prijs,
        LocalDate ingangsdatum,
        LocalDate einddatum
) {
}
