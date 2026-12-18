package nl.rotterdam.verbonden.remote_local.features.mock_betalen;

import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagMelding;
import nl.rotterdam.verbonden.core.online_betalen.BetalingGestart;
import nl.rotterdam.verbonden.core.online_betalen.OnlineBetaalService;
import nl.rotterdam.verbonden.core.online_betalen.StartBetalingOpdracht;
import nl.rotterdam.verbonden.remote_local.features.mock_betalen.ui.MockBetaalPage;
import org.apache.wicket.request.Url;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Mock-betaalprovider voor lokale ontwikkeling: stuurt de burger naar de {@link MockBetaalPage mock-betaalpagina}
 * in plaats van naar een echte betaalprovider.
 * <p>
 * De retour-URL wordt hier bewaard en niet in de URL van de mock-betaalpagina meegegeven, zodat die pagina geen
 * open redirect is.
 * <p>
 * De uitslag die op de mock-betaalpagina gekozen is, onthoudt de mock ook, zodat Verbonden hem kan opvragen als de
 * melding uitblijft (zie {@link MockBetaalprovider#rondBetalingAfZonderMelding}). Alles staat in het geheugen: na
 * een herstart kent de mock geen uitslagen meer.
 */
@Component
public class MockOnlineBetaalService implements OnlineBetaalService {

    private final Map<String, String> retourUrls = new ConcurrentHashMap<>();
    private final Map<String, BetaalUitslag> uitslagen = new ConcurrentHashMap<>();

    @Override
    public BetalingGestart startBetaling(StartBetalingOpdracht opdracht) {
        retourUrls.put(opdracht.betalingskenmerk(), opdracht.retourUrl());
        RequestCycle cycle = RequestCycle.get();
        String url = cycle.getUrlRenderer().renderFullUrl(Url.parse(cycle.urlFor(MockBetaalPage.class,
                new PageParameters().set(MockBetaalPage.KENMERK, opdracht.betalingskenmerk()))));
        return new BetalingGestart(url, externeReferentie(opdracht.betalingskenmerk()));
    }

    @Override
    public Optional<BetaalUitslagMelding> vraagUitslagOp(String betalingskenmerk, String externeReferentie) {
        return Optional.ofNullable(uitslagen.get(betalingskenmerk))
                .map(uitslag -> new BetaalUitslagMelding(betalingskenmerk, externeReferentie(betalingskenmerk), null,
                        uitslag));
    }

    /** Onthoudt de uitslag die de burger op de mock-betaalpagina koos. */
    void legUitslagVast(String betalingskenmerk, BetaalUitslag uitslag) {
        uitslagen.put(betalingskenmerk, uitslag);
    }

    private static String externeReferentie(String betalingskenmerk) {
        return "mock-" + betalingskenmerk;
    }

    public Optional<String> findRetourUrl(String betalingskenmerk) {
        return Optional.ofNullable(retourUrls.get(betalingskenmerk));
    }
}
