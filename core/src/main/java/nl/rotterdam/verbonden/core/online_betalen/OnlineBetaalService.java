package nl.rotterdam.verbonden.core.online_betalen;

import java.util.Optional;

/**
 * Start een online betaling bij een betaalprovider. De implementatie komt uit een adapter-module: een mock voor
 * lokale ontwikkeling, of een koppeling met een echte betaalprovider.
 * <p>
 * De uitslag van de betaling komt later en los van de browser binnen. De adapter meldt die aan
 * {@link BetaalUitslagVerwerker}. Wat de browser na het betalen meestuurt naar de
 * {@link StartBetalingOpdracht#retourUrl() retour-URL}, is onbetrouwbaar en wordt niet gebruikt. Komt de melding
 * niet aan, dan vraagt Verbonden de uitslag zelf op met {@link #vraagUitslagOp}.
 */
public interface OnlineBetaalService {

    /**
     * Maakt de betaling aan bij de betaalprovider.
     *
     * @return de URL waar de browser van de burger heen moet om te betalen
     * @throws OnlineBetalenNietBeschikbaarException wanneer de betaalprovider de betaling niet kan aanmaken
     */
    BetalingGestart startBetaling(StartBetalingOpdracht opdracht);

    /**
     * Vraagt de uitslag van een betaling op bij de betaalprovider. Verbonden doet dit als een betaling al een tijd
     * op de uitslag wacht, voor het geval de melding aan {@link BetaalUitslagVerwerker} niet is aangekomen, en als
     * een medewerker erom vraagt. Een gevonden uitslag verwerkt Verbonden precies zoals een melding.
     * <p>
     * Standaard kent een adapter geen uitslag ({@link Optional#empty()}): een adapter zonder deze methode blijft
     * werken, maar dan kan alleen een medewerker de uitslag nog vastleggen.
     *
     * @param betalingskenmerk  het kenmerk uit {@link StartBetalingOpdracht#betalingskenmerk()}
     * @param externeReferentie het kenmerk bij de betaalprovider uit {@link BetalingGestart#externeReferentie()},
     *                          of {@code null} als de adapter dat niet gaf
     * @return de definitieve uitslag, met hetzelfde betalingskenmerk; {@link Optional#empty()} zolang de
     *         betaalprovider nog geen definitieve uitslag heeft
     * @throws OnlineBetalenNietBeschikbaarException wanneer de betaalprovider nu niet bereikbaar is
     */
    default Optional<BetaalUitslagMelding> vraagUitslagOp(String betalingskenmerk, String externeReferentie) {
        return Optional.empty();
    }
}
