package nl.rotterdam.verbonden.core.integration_test;

import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagMelding;
import nl.rotterdam.verbonden.core.online_betalen.BetalingGestart;
import nl.rotterdam.verbonden.core.online_betalen.OnlineBetaalService;
import nl.rotterdam.verbonden.core.online_betalen.OnlineBetalenNietBeschikbaarException;
import nl.rotterdam.verbonden.core.online_betalen.StartBetalingOpdracht;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Test-only stand-in voor {@link OnlineBetaalService}, om dezelfde reden als {@link TestPersonLookupService}.
 * Onthoudt de opdrachten, kent de uitslagen die een test opgeeft, en kan doen alsof de betaalprovider niet bereikbaar
 * is. De Spring-context wordt gedeeld tussen testklassen: roep {@link #reset()} aan in een {@code @AfterEach}.
 */
@Component
public class TestOnlineBetaalService implements OnlineBetaalService {

    public static final String BETAALPAGINA = "https://betaalprovider.test/betalen/";

    private final List<StartBetalingOpdracht> opdrachten = new CopyOnWriteArrayList<>();
    private final Map<String, BetaalUitslag> uitslagen = new ConcurrentHashMap<>();
    private final Set<String> nietBereikbaarBijOpvragen = ConcurrentHashMap.newKeySet();
    private final List<String> opgevraagd = new CopyOnWriteArrayList<>();
    private volatile boolean nietBeschikbaar;

    @Override
    public BetalingGestart startBetaling(StartBetalingOpdracht opdracht) {
        if (nietBeschikbaar) {
            throw new OnlineBetalenNietBeschikbaarException("Betaalprovider niet bereikbaar (test)", null);
        }
        opdrachten.add(opdracht);
        return new BetalingGestart(BETAALPAGINA + opdracht.betalingskenmerk(), "extern-" + opdracht.betalingskenmerk());
    }

    @Override
    public Optional<BetaalUitslagMelding> vraagUitslagOp(String betalingskenmerk, String externeReferentie) {
        opgevraagd.add(betalingskenmerk);
        if (nietBeschikbaar || nietBereikbaarBijOpvragen.contains(betalingskenmerk)) {
            throw new OnlineBetalenNietBeschikbaarException("Betaalprovider niet bereikbaar (test)", null);
        }
        return Optional.ofNullable(uitslagen.get(betalingskenmerk))
                .map(uitslag -> new BetaalUitslagMelding(betalingskenmerk, externeReferentie, null, uitslag));
    }

    public StartBetalingOpdracht laatsteOpdracht() {
        return opdrachten.getLast();
    }

    public List<StartBetalingOpdracht> opdrachten() {
        return List.copyOf(opdrachten);
    }

    /** De betaalprovider kent deze uitslag, maar heeft hem (nog) niet gemeld. */
    public void kentUitslag(String betalingskenmerk, BetaalUitslag uitslag) {
        uitslagen.put(betalingskenmerk, uitslag);
    }

    /** Opvragen van de uitslag van deze betaling mislukt. */
    public void zetNietBereikbaarBijOpvragen(String betalingskenmerk) {
        nietBereikbaarBijOpvragen.add(betalingskenmerk);
    }

    /** De betalingskenmerken waarvan de uitslag is opgevraagd. */
    public List<String> opgevraagd() {
        return List.copyOf(opgevraagd);
    }

    public void zetNietBeschikbaar() {
        nietBeschikbaar = true;
    }

    public void reset() {
        opdrachten.clear();
        uitslagen.clear();
        nietBereikbaarBijOpvragen.clear();
        opgevraagd.clear();
        nietBeschikbaar = false;
    }
}
