package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BeschikbareLocatiePlanningDto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Vrije tijdsloten voor een ceremonie, en het boeken van een afspraak daarop. Kijkt niet naar de status van het
 * dossier: of het dossier gewijzigd mag worden, bepaalt de aanroeper (de burger alleen bij een concept, een
 * medewerker altijd).
 *
 * <p>Voor een dossier telt het tijdslot dat het zelf al heeft geboekt als vrij, zodat het opnieuw gekozen en
 * bevestigd kan worden.</p>
 */
public interface AfspraakPlanningService {

    /**
     * De eerste dag binnen de planningsperiode met een vrij tijdslot, of {@code null} als die er niet is. Dat is
     * dezelfde periode waarin de burger een datum kan kiezen.
     */
    LocalDate findEersteGelegenheid(long huwelijkstypeId);

    Set<LocalDate> findBeschikbareDatums(UUID dossierId, YearMonth maand);

    List<LocalDateTime> findBeschikbareSlots(UUID dossierId, YearMonth maand);

    /**
     * Alle vrije tijdsloten binnen de planningsperiode.
     */
    List<LocalDateTime> findAllBeschikbareSlots(UUID dossierId);

    BeschikbareLocatiePlanningDto findBeschikbareLocaties(UUID dossierId);

    /**
     * Verplaatst de afspraak, als die er is, naar de gekozen locatie op dezelfde datum en tijd.
     *
     * @throws nl.rotterdam.verbonden.core.features.marriage_intake.domain.TijdslotNietBeschikbaarException
     *         wanneer de locatie dan niet vrij is
     */
    void verplaatsAfspraakNaarGekozenLocatie(UUID dossierId);

    List<LocalTime> findBeschikbareTijden(UUID dossierId, LocalDate datum);

    /**
     * Boekt een afspraak voor het dossier op een vrij tijdslot, en vervangt daarmee een eerdere afspraak. Boeken twee
     * paren tegelijk hetzelfde tijdslot, dan krijgt alleen het eerste paar het.
     *
     * @throws nl.rotterdam.verbonden.core.features.marriage_intake.domain.TijdslotNietBeschikbaarException
     *         wanneer er op dat moment geen vrij tijdslot is
     */
    void boekAfspraak(UUID dossierId, LocalDate datum, LocalTime startTijd);

    void verwijderAfspraak(UUID dossierId);

    /**
     * Of het dossier een afspraak heeft die niet meer kan: de datum en tijd zijn voorbij, de locatie is dan niet meer
     * beschikbaar, of een ander dossier heeft hetzelfde tijdslot. Een datum die inmiddels vóór de planningsperiode
     * valt, kan nog wel: het paar koos hem op tijd, of een medewerker koos hem.
     *
     * <p>De afspraak van een geïmporteerd dossier vervalt nooit: die is in het andere systeem gemaakt en hoeft niet op
     * de tijdsloten van Verbonden te passen.</p>
     *
     * @return {@code false} als de afspraak nog kan, of als het dossier geen afspraak heeft
     */
    boolean isTijdslotVervallen(UUID dossierId);

    /**
     * Na een wijziging van de ceremonie past de bestaande afspraak mogelijk niet meer: het slottarief en de locatie
     * horen bij het tijdslot van de oude ceremonie. Boekt de afspraak opnieuw op dezelfde datum en tijd, voor de
     * huidige ceremonie van het dossier. Is daar geen vrij tijdslot voor, dan vervalt de afspraak.
     *
     * @return {@code false} als de afspraak is vervallen; {@code true} als die opnieuw is geboekt of als het dossier
     * geen afspraak had
     */
    boolean herboekNaCeremoniewijziging(UUID dossierId);
}
