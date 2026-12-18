package nl.rotterdam.verbonden.core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Configuratie voor online betalen.
 * <ul>
 *   <li>{@code verbonden.online-betalen.uitslag-opvragen-na} — hoe lang een betaling op de uitslag van de
 *       betaalprovider wacht voordat Verbonden die zelf opvraagt (standaard 15 minuten).</li>
 *   <li>{@code verbonden.online-betalen.uitslag-opvragen-interval} — hoe vaak Verbonden zoekt naar betalingen die
 *       zo lang wachten (standaard 5 minuten).</li>
 * </ul>
 */
@Component
@ConfigurationProperties(prefix = "verbonden.online-betalen")
public class OnlineBetalenConfig {

    private Duration uitslagOpvragenNa = Duration.ofMinutes(15);
    private Duration uitslagOpvragenInterval = Duration.ofMinutes(5);

    public Duration getUitslagOpvragenNa() {
        return uitslagOpvragenNa;
    }

    public void setUitslagOpvragenNa(Duration uitslagOpvragenNa) {
        this.uitslagOpvragenNa = uitslagOpvragenNa;
    }

    public Duration getUitslagOpvragenInterval() {
        return uitslagOpvragenInterval;
    }

    public void setUitslagOpvragenInterval(Duration uitslagOpvragenInterval) {
        this.uitslagOpvragenInterval = uitslagOpvragenInterval;
    }
}
