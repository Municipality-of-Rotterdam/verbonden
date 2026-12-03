package nl.rotterdam.verbonden.core.features.location_administration.domain;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.domain.Bedrag;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

public record CreateBeschikbaarheidDto(
        long locatieId,
        CeremonieSoort ceremonieSoort,
        DayOfWeek dagVanDeWeek,
        LocalTime startTijd,
        LocalTime eindTijd,
        int duurInMinuten,
        Bedrag prijs,
        LocalDate ingangsdatum,
        LocalDate einddatum
) {
}
