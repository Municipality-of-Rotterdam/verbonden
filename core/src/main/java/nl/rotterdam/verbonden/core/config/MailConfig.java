package nl.rotterdam.verbonden.core.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Configuratie voor het versturen van e-mail. De mailserver zelf stelt u in met de standaard Spring-instellingen
 * ({@code spring.mail.host}, {@code spring.mail.port}, {@code spring.mail.username}, ...).
 * <ul>
 *   <li>{@code verbonden.mail.afzender-adres} — het e-mailadres van de afzender.</li>
 *   <li>{@code verbonden.mail.afzender-naam} — de naam van de afzender.</li>
 *   <li>{@code verbonden.mail.max-pogingen} — hoe vaak het verzenden van één e-mail wordt geprobeerd, de eerste
 *       poging meegeteld (standaard 5).</li>
 *   <li>{@code verbonden.mail.wachttijd} — wachttijd na de eerste mislukte poging (standaard 1 minuut).</li>
 *   <li>{@code verbonden.mail.back-off-factor} — de wachttijd wordt na elke mislukte poging hiermee
 *       vermenigvuldigd (standaard 2).</li>
 *   <li>{@code verbonden.mail.max-wachttijd} — de wachttijd wordt nooit langer dan dit (standaard 1 uur).</li>
 *   <li>{@code verbonden.mail.verwerk-interval} — hoe vaak wordt gezocht naar e-mails die verstuurd moeten
 *       worden (standaard 15 seconden).</li>
 *   <li>{@code verbonden.mail.ondertekening} — de ondertekening onder een e-mail die een medewerker opstelt,
 *       bijvoorbeeld de afdeling en de gemeente; scheid regels met {@code \n} (standaard de afzender-naam).</li>
 *   <li>{@code verbonden.mail.antwoord-adres} — het e-mailadres waar de partners hun antwoord naartoe sturen. Is
 *       het ingesteld, dan noemt de standaardtekst van een opgestelde e-mail dit adres (standaard niet ingesteld).</li>
 *   <li>{@code verbonden.mail.wijzigen-url} — verplicht: de pagina waar partners na het indienen hun keuzes
 *       aanpassen of annuleren. De bevestigingsmail noemt deze pagina.</li>
 *   <li>{@code verbonden.mail.wijzigen-voorwaarden} — verplicht: wat aanpassen of annuleren kost en tot wanneer het
 *       gratis kan. De bevestigingsmail toont het bij {@code wijzigen-url}.</li>
 *   <li>{@code verbonden.mail.getuigen-url} — verplicht: de pagina waar partners de gegevens van hun getuigen
 *       doorgeven.</li>
 *   <li>{@code verbonden.mail.telefoonnummer} — verplicht: het telefoonnummer voor vragen, onderaan de
 *       bevestigingsmail.</li>
 *   <li>{@code verbonden.mail.max-bijlagen-grootte} — de grootte die de bijlagen van een opgestelde e-mail samen
 *       mogen hebben (standaard 15MB). Bijlagen worden in een e-mail ongeveer een derde groter; 15MB wordt zo
 *       ongeveer 20MB en blijft onder de 25MB die veel mailservers toestaan. Stem dit af op de mailserver.</li>
 * </ul>
 * Ontbreekt een verplichte instelling, dan start de applicatie niet; de foutmelding noemt alle ontbrekende
 * instellingen.
 */
@Component
@ConfigurationProperties(prefix = "verbonden.mail")
public class MailConfig implements InitializingBean {

    private String afzenderAdres = "noreply@rotterdam.nl";
    private String afzenderNaam = "Gemeente Rotterdam";
    private int maxPogingen = 5;
    private Duration wachttijd = Duration.ofMinutes(1);
    private double backOffFactor = 2.0;
    private Duration maxWachttijd = Duration.ofHours(1);
    private Duration verwerkInterval = Duration.ofSeconds(15);
    private String ondertekening;
    private String antwoordAdres;
    private String wijzigenUrl;
    private String wijzigenVoorwaarden;
    private String getuigenUrl;
    private String telefoonnummer;
    private DataSize maxBijlagenGrootte = DataSize.ofMegabytes(15);

    @Override
    public void afterPropertiesSet() {
        controleerVerplichteInstellingen();
    }

    /** Gooit een fout die alle verplichte instellingen noemt die leeg zijn. */
    void controleerVerplichteInstellingen() {
        Map<String, String> verplicht = new LinkedHashMap<>();
        verplicht.put("verbonden.mail.wijzigen-url", wijzigenUrl);
        verplicht.put("verbonden.mail.wijzigen-voorwaarden", wijzigenVoorwaarden);
        verplicht.put("verbonden.mail.getuigen-url", getuigenUrl);
        verplicht.put("verbonden.mail.telefoonnummer", telefoonnummer);
        String ontbrekend = String.join(", ", verplicht.entrySet().stream()
                .filter(instelling -> instelling.getValue() == null || instelling.getValue().isBlank())
                .map(Map.Entry::getKey)
                .toList());
        if (!ontbrekend.isEmpty()) {
            throw new IllegalStateException("Stel deze verplichte e-mailinstellingen in (zie MailConfig): " + ontbrekend);
        }
    }

    public String getAfzenderAdres() {
        return afzenderAdres;
    }

    public void setAfzenderAdres(String afzenderAdres) {
        this.afzenderAdres = afzenderAdres;
    }

    public String getAfzenderNaam() {
        return afzenderNaam;
    }

    public void setAfzenderNaam(String afzenderNaam) {
        this.afzenderNaam = afzenderNaam;
    }

    public int getMaxPogingen() {
        return maxPogingen;
    }

    public void setMaxPogingen(int maxPogingen) {
        this.maxPogingen = maxPogingen;
    }

    public Duration getWachttijd() {
        return wachttijd;
    }

    public void setWachttijd(Duration wachttijd) {
        this.wachttijd = wachttijd;
    }

    public double getBackOffFactor() {
        return backOffFactor;
    }

    public void setBackOffFactor(double backOffFactor) {
        this.backOffFactor = backOffFactor;
    }

    public Duration getMaxWachttijd() {
        return maxWachttijd;
    }

    public void setMaxWachttijd(Duration maxWachttijd) {
        this.maxWachttijd = maxWachttijd;
    }

    public Duration getVerwerkInterval() {
        return verwerkInterval;
    }

    public void setVerwerkInterval(Duration verwerkInterval) {
        this.verwerkInterval = verwerkInterval;
    }

    public String getOndertekening() {
        return ondertekening != null ? ondertekening : afzenderNaam;
    }

    public void setOndertekening(String ondertekening) {
        this.ondertekening = ondertekening;
    }

    public String getAntwoordAdres() {
        return antwoordAdres;
    }

    public void setAntwoordAdres(String antwoordAdres) {
        this.antwoordAdres = antwoordAdres;
    }

    public String getWijzigenUrl() {
        return wijzigenUrl;
    }

    public void setWijzigenUrl(String wijzigenUrl) {
        this.wijzigenUrl = wijzigenUrl;
    }

    public String getWijzigenVoorwaarden() {
        return wijzigenVoorwaarden;
    }

    public void setWijzigenVoorwaarden(String wijzigenVoorwaarden) {
        this.wijzigenVoorwaarden = wijzigenVoorwaarden;
    }

    public String getGetuigenUrl() {
        return getuigenUrl;
    }

    public void setGetuigenUrl(String getuigenUrl) {
        this.getuigenUrl = getuigenUrl;
    }

    public String getTelefoonnummer() {
        return telefoonnummer;
    }

    public void setTelefoonnummer(String telefoonnummer) {
        this.telefoonnummer = telefoonnummer;
    }

    public DataSize getMaxBijlagenGrootte() {
        return maxBijlagenGrootte;
    }

    public void setMaxBijlagenGrootte(DataSize maxBijlagenGrootte) {
        this.maxBijlagenGrootte = maxBijlagenGrootte;
    }
}
