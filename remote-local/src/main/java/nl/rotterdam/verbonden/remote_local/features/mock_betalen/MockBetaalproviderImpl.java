package nl.rotterdam.verbonden.remote_local.features.mock_betalen;

import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagMelding;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslagVerwerker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Component
class MockBetaalproviderImpl implements MockBetaalprovider {

    private static final Logger LOG = LoggerFactory.getLogger(MockBetaalproviderImpl.class);

    private final MockOnlineBetaalService mockOnlineBetaalService;
    private final BetaalUitslagVerwerker verwerker;

    MockBetaalproviderImpl(MockOnlineBetaalService mockOnlineBetaalService, BetaalUitslagVerwerker verwerker) {
        this.mockOnlineBetaalService = mockOnlineBetaalService;
        this.verwerker = verwerker;
    }

    @Override
    public String rondBetalingAf(String betalingskenmerk, BetaalUitslag uitslag, Duration vertraging) {
        String retourUrl = rondBetalingAfZonderMelding(betalingskenmerk, uitslag);
        BetaalUitslagMelding melding = new BetaalUitslagMelding(betalingskenmerk, null, null, uitslag);
        if (vertraging.isPositive()) {
            // Zonder exceptionally verdwijnt een fout in de verwerking ongemerkt en blijft het dossier hangen
            CompletableFuture.runAsync(() -> verwerker.verwerkUitslag(melding),
                            CompletableFuture.delayedExecutor(vertraging.toMillis(), TimeUnit.MILLISECONDS))
                    .exceptionally(fout -> {
                        LOG.error("Verwerken van de vertraagde betaaluitslag {} mislukt", betalingskenmerk, fout);
                        return null;
                    });
        } else {
            verwerker.verwerkUitslag(melding);
        }
        return retourUrl;
    }

    @Override
    public String rondBetalingAfZonderMelding(String betalingskenmerk, BetaalUitslag uitslag) {
        String retourUrl = mockOnlineBetaalService.findRetourUrl(betalingskenmerk)
                .orElseThrow(() -> new IllegalArgumentException("Onbekend betalingskenmerk: " + betalingskenmerk));
        // Zo kan Verbonden de uitslag opvragen, ook als de melding (nog) niet is aangekomen
        mockOnlineBetaalService.legUitslagVast(betalingskenmerk, uitslag);
        return retourUrl;
    }
}
