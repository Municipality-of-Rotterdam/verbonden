package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import nl.rotterdam.verbonden.core.domain.Bedrag;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Wat een ingediend dossier kost tegenover wat het paar heeft betaald. Dit is de enige berekening daarvan: beheer
 * (te veel betaald, de stand van een betaalmutatie, betalen aan de balie) en de burger (te betalen, online betalen)
 * gebruiken allemaal deze.
 * <p>
 * Het dossier kost de totaalprijs plus de handmatige betaalmutaties; een automatische mutatie (prijswijziging) zit
 * al in de totaalprijs. Heeft het paar meer betaald dan het dossier kost zonder de mutaties die nog open staan, dan
 * wordt dat {@linkplain #overschot() overschot} verrekend met die open mutaties, de oudste eerst. Per mutatie betaalt
 * het paar alleen wat daarna nog over is. Wat van het overschot overblijft, is te veel betaald.
 * <p>
 * Niets hiervan wordt opgeslagen. Wordt het dossier later weer duurder, dan is een verrekende mutatie vanzelf weer
 * (deels) te betalen. Een betaling voor het restant van een mutatie zet die mutatie op betaald; het verrekende deel
 * is dan opgebruikt.
 */
public final class BetaalSaldo {

    /**
     * Een betaalmutatie van het dossier, als invoer.
     *
     * @param prijswijziging of de mutatie het verschil is doordat het dossier duurder werd (zit al in de totaalprijs)
     * @param betaald        of er een gelukte betaling voor de mutatie is
     */
    public record Mutatie(long id, Bedrag bedrag, boolean prijswijziging, boolean betaald) {
    }

    private final Bedrag overschot;
    private final Bedrag teVeelBetaald;
    private final boolean afspraak;
    private final Map<Long, Bedrag> verrekend;
    private final Map<Long, Bedrag> teBetalen;

    private BetaalSaldo(Bedrag overschot, Bedrag teVeelBetaald, boolean afspraak, Map<Long, Bedrag> verrekend,
                        Map<Long, Bedrag> teBetalen) {
        this.overschot = overschot;
        this.teVeelBetaald = teVeelBetaald;
        this.afspraak = afspraak;
        this.verrekend = verrekend;
        this.teBetalen = teBetalen;
    }

    /**
     * @param totaalPrijs wat ceremonie, locatie en extra's nu kosten
     * @param afspraak    of het dossier een afspraak heeft. Zonder afspraak telt het tarief van het tijdslot niet mee
     *                    in de totaalprijs, dus staat nog niet vast of er te veel is betaald.
     * @param betaald     de som van alle gelukte betalingen: de aanvraag en de mutaties
     * @param mutaties    alle betaalmutaties van het dossier, de oudste eerst
     */
    public static BetaalSaldo bereken(Bedrag totaalPrijs, boolean afspraak, Bedrag betaald, List<Mutatie> mutaties) {
        Bedrag handmatig = som(mutaties.stream().filter(mutatie -> !mutatie.prijswijziging()).toList());
        List<Mutatie> open = mutaties.stream().filter(mutatie -> !mutatie.betaald()).toList();
        Bedrag kosten = totaalPrijs.plus(handmatig);

        Bedrag overschot = max(Bedrag.ZERO, betaald.plus(som(open)).minus(kosten));
        Bedrag overgebleven = overschot;
        Map<Long, Bedrag> verrekend = new HashMap<>();
        Map<Long, Bedrag> teBetalen = new HashMap<>();
        for (Mutatie mutatie : open) {
            Bedrag deel = min(mutatie.bedrag(), overgebleven);
            overgebleven = overgebleven.minus(deel);
            verrekend.put(mutatie.id(), deel);
            teBetalen.put(mutatie.id(), mutatie.bedrag().minus(deel));
        }
        return new BetaalSaldo(overschot, overgebleven, afspraak, verrekend, teBetalen);
    }

    /**
     * Wat er al betaald is of als mutatie openstaat, bovenop wat het dossier kost; {@link Bedrag#ZERO} als dat er niet
     * is. Dit bedrag wordt verrekend met de open mutaties. Telt ook zonder afspraak.
     */
    public Bedrag overschot() {
        return overschot;
    }

    /**
     * Hoeveel het paar te veel heeft betaald, na verrekening met de open mutaties. Terugbetalen gaat buiten Verbonden
     * om.
     *
     * @return leeg als er niet te veel betaald is, of als er geen afspraak is: dan staat de prijs nog niet vast
     */
    public Optional<Bedrag> teVeelBetaald() {
        return afspraak && teVeelBetaald.isPositive() ? Optional.of(teVeelBetaald) : Optional.empty();
    }

    /**
     * Wat het paar voor deze mutatie nog moet betalen; {@link Bedrag#ZERO} als de mutatie betaald of helemaal
     * verrekend is.
     */
    public Bedrag teBetalen(long mutatieId) {
        return teBetalen.getOrDefault(mutatieId, Bedrag.ZERO);
    }

    /** Welk deel van deze open mutatie verrekend is met wat te veel betaald is; {@link Bedrag#ZERO} als niets. */
    public Bedrag verrekend(long mutatieId) {
        return verrekend.getOrDefault(mutatieId, Bedrag.ZERO);
    }

    private static Bedrag som(List<Mutatie> mutaties) {
        return mutaties.stream().map(Mutatie::bedrag).reduce(Bedrag.ZERO, Bedrag::plus);
    }

    private static Bedrag max(Bedrag a, Bedrag b) {
        return a.compareTo(b) >= 0 ? a : b;
    }

    private static Bedrag min(Bedrag a, Bedrag b) {
        return a.compareTo(b) <= 0 ? a : b;
    }
}
