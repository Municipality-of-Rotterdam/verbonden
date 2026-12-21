package nl.rotterdam.verbonden.core.features.dossier_mail.application;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MailTemplateTest {

    @Test
    void render_vultWaardenIn_enMaaktZeVeiligVoorHtml() {
        MailTemplate template = MailTemplate.laad("bevestiging-indiening.html");

        String html = template.render(waarden("Jan <b>&</b> Piet"));

        assertThat(html).contains("Beste Jan &lt;b&gt;&amp;&lt;/b&gt; Piet,");
        assertThat(html).doesNotContain("{{");
    }

    @Test
    void render_herhaaltLijstenEnToontSectiesAlleenAlsErEenWaardeIs() {
        MailTemplate template = MailTemplate.laad("bevestiging-indiening.html");
        Map<String, Object> waarden = waarden("Jan en Piet");
        waarden.put("totaalPrijs", "");
        waarden.put("extras", List.of(Map.of("naam", "Ringen", "prijs", "")));

        String html = template.render(waarden);

        assertThat(html).contains("<li>Kwik</li>").contains("<li>Kwek</li>");
        assertThat(html).contains("<li>Ringen</li>").doesNotContain("U hebt geen extra's gekozen.");
        assertThat(html).contains("Kosten ceremonie</td>").doesNotContain("Totaalbedrag:");
    }

    @Test
    void render_toontGekozenNaamAlleenAlsErEenIs() {
        String html = MailTemplate.laad("bevestiging-indiening.html").render(waarden("Jan en Piet"));

        assertThat(html).contains("<li>Jan<br>Gekozen naam: Jan Jansen</li>").contains("<li>Piet</li>");
    }

    @Test
    void render_toontVideogesprekAlleenBijGroteCeremonie() {
        String klein = MailTemplate.laad("bevestiging-indiening.html").render(waarden("Jan en Piet"));
        assertThat(klein)
                .doesNotContain("uitnodiging voor een videobelgesprek")
                .doesNotContain("locatieverklaring")
                .contains("Gegevens van uw getuigen");

        Map<String, Object> waarden = waarden("Jan en Piet");
        waarden.put("isGroot", true);
        String groot = MailTemplate.laad("bevestiging-indiening-groot.html").render(waarden);
        assertThat(groot).contains("uitnodiging voor een videobelgesprek", "Aantal bezoekers", "locatieverklaring",
                "trouwambtenaar", "https://concern.ir.rotterdam.nl/verbonden");
    }

    @Test
    void render_kiestOnderwerpOpBasisVanRegistratietype() {
        Map<String, Object> waarden = waarden("Jan en Piet");
        waarden.put("registratieTypeOnderwerp", "geregistreerd partnerschap");

        String html = MailTemplate.laad("bevestiging-indiening.html").render(waarden);

        assertThat(html).contains("<title>Bevestiging melding geregistreerd partnerschap</title>");
    }

    @Test
    void render_noemtDeBetalingAlleenAlsErIsBetaald() {
        String gratis = MailTemplate.laad("bevestiging-indiening.html").render(waarden("Jan en Piet"));
        assertThat(gratis).contains("U hebt uw melding gedaan en uw keuzes gemaakt.").doesNotContain("betaling");

        Map<String, Object> waarden = waarden("Jan en Piet");
        waarden.put("betaald", true);
        String betaald = MailTemplate.laad("bevestiging-indiening.html").render(waarden);
        assertThat(betaald).contains("U hebt uw melding gedaan en uw keuzes gemaakt. Uw betaling is ontvangen.");
    }

    @Test
    void render_noemtDePaginasEnHetTelefoonnummerUitDeInstellingen() {
        String html = MailTemplate.laad("bevestiging-indiening.html").render(waarden("Jan en Piet"));

        assertThat(html)
                .contains("Aanpassen kan 3 dagen gratis.", "Aanpassen of annuleren kan via https://concern.ir.rotterdam.nl/verbonden")
                .contains("extra gegevens van uw getuigen door via https://concern.ir.rotterdam.nl/verbonden.")
                .contains("Hebt u vragen? Bel 14 000.");
    }

    @Test
    void render_noemtHetAntwoordadresAlleenAlsHetIsIngesteld() {
        String zonder = MailTemplate.laad("bevestiging-indiening.html").render(waarden("Jan en Piet"));
        assertThat(zonder).doesNotContain("Mail naar");

        Map<String, Object> waarden = waarden("Jan en Piet");
        waarden.put("antwoordAdres", "info@example.org");
        String met = MailTemplate.laad("bevestiging-indiening.html").render(waarden);
        assertThat(met).contains("Of stuur een e-mail naar info@example.org.");
    }

    @Test
    void render_zetElkeRegelVanDeOndertekeningOpEenEigenRegel() {
        Map<String, Object> waarden = waarden("Jan en Piet");
        waarden.put("ondertekening", List.of(Map.of("regel", "Afdeling Burgerzaken"), Map.of("regel", "Gemeente Voorbeeldstad")));

        String html = MailTemplate.laad("bevestiging-indiening.html").render(waarden);

        assertThat(html).contains("Met vriendelijke groet,<br>Afdeling Burgerzaken<br>Gemeente Voorbeeldstad</p>");
    }

    @Test
    void render_zetDeAfzendernaamInDeKop() {
        String html = MailTemplate.laad("bevestiging-indiening.html").render(waarden("Jan en Piet"));

        assertThat(html).contains("Gemeente Voorbeeldstad").doesNotContain("Gemeente Rotterdam");
    }

    @Test
    void render_zonderExtras_toontDatErGeenExtrasZijn() {
        String html = MailTemplate.laad("bevestiging-indiening.html").render(waarden("Jan en Piet"));

        assertThat(html).contains("U hebt geen extra's gekozen.");
    }

    @Test
    void render_waardeMetTemplateTekens_wordtNietOpnieuwAlsTemplateGelezen() {
        String html = MailTemplate.laad("bevestiging-indiening.html").render(waarden("{{onbekend}} $1"));

        assertThat(html).contains("Beste {{onbekend}} $1,");
    }

    @Test
    void render_onbekendeNaam_geeftEenFout() {
        Map<String, Object> waarden = waarden("Jan en Piet");
        waarden.remove("locatie");

        assertThatThrownBy(() -> MailTemplate.laad("bevestiging-indiening.html").render(waarden))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("locatie");
    }

    @Test
    void render_onbekendeSectienaam_geeftEenFout() {
        Map<String, Object> waarden = waarden("Jan en Piet");
        waarden.remove("isGroot");

        assertThatThrownBy(() -> MailTemplate.laad("bevestiging-indiening.html").render(waarden))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("isGroot");
    }

    @Test
    void render_ondersteuntMustacheSyntaxEnNullwaarden() {
        Map<String, Object> waarden = mustacheWaarden();

        String html = MailTemplate.laad("test-mustache.html").render(waarden);

        assertThat(html).isEqualTo("Jan &lt;Piet&gt;||leeg|zichtbaar|Ouder(Kind)|Jan &lt;Piet&gt;\n|geen\n");
    }

    @Test
    void render_onbekendeInverseSectienaam_geeftEenFout() {
        Map<String, Object> waarden = mustacheWaarden();
        waarden.remove("optioneel");

        assertThatThrownBy(() -> MailTemplate.laad("test-mustache.html").render(waarden))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("optioneel");
    }

    @Test
    void render_toontTaalEnAantalBezoekers() {
        String html = MailTemplate.laad("bevestiging-indiening.html").render(waarden("Jan en Piet"));

        assertThat(html).contains("Taal van de ceremonie", "Nederlands", "Aantal aanwezigen",
                "Kosten ceremonie</td>", "Kosten trouwlocatie", "€ 100,00");
    }

    @Test
    void laad_onbekendeTemplate_geeftEenFout() {
        assertThatThrownBy(() -> MailTemplate.laad("bestaat-niet.html"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Map<String, Object> mustacheWaarden() {
        Map<String, Object> waarden = new HashMap<>();
        waarden.put("partner", Map.of("naam", "Jan <Piet>"));
        waarden.put("leeg", "");
        waarden.put("spaties", " ");
        waarden.put("kinderen", List.of(Map.of("naam", "Ouder",
                "kinderen", List.of(Map.of("naam", "Kind")))));
        waarden.put("optioneleTekst", null);
        waarden.put("optioneel", null);
        return waarden;
    }

    private static Map<String, Object> partner(String naam, String gekozenNaam) {
        Map<String, Object> partner = new HashMap<>();
        partner.put("naam", naam);
        partner.put("gekozenNaam", gekozenNaam);
        return partner;
    }

    private static Map<String, Object> waarden(String aanhef) {
        Map<String, Object> waarden = new HashMap<>();
        waarden.put("afzenderNaam", "Gemeente Voorbeeldstad");
        waarden.put("aanhef", aanhef);
        waarden.put("registratieType", "Huwelijk");
        waarden.put("registratieTypeTekst", "trouwen");
        waarden.put("registratieTypeOnderwerp", "huwelijk");
        waarden.put("huwelijkstype", "Gratis");
        waarden.put("taal", "Nederlands");
        waarden.put("aantalBezoekers", "0");
        waarden.put("ceremoniePrijs", "0");
        waarden.put("locatiePrijs", "€ 100,00");
        waarden.put("datum", "1 januari 2027");
        waarden.put("tijd", "09:00");
        waarden.put("locatie", "Stadhuis");
        waarden.put("partners", List.of(partner("Jan", "Jan Jansen"), partner("Piet", null)));
        waarden.put("getuigen", List.of(Map.of("naam", "Kwik"), Map.of("naam", "Kwek")));
        waarden.put("extras", List.of());
        waarden.put("totaalPrijs", "€ 100,00");
        waarden.put("betaald", false);
        waarden.put("isGroot", false);
        waarden.put("wijzigenUrl", "https://concern.ir.rotterdam.nl/verbonden");
        waarden.put("wijzigenVoorwaarden", "Aanpassen kan 3 dagen gratis.");
        waarden.put("getuigenUrl", "https://concern.ir.rotterdam.nl/verbonden");
        waarden.put("telefoonnummer", "14 000");
        waarden.put("antwoordAdres", null);
        waarden.put("ondertekening", List.of(Map.of("regel", "Gemeente Voorbeeldstad")));
        return waarden;
    }
}
