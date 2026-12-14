package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.markup.html.form.RadioGroup;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.util.visit.IVisit;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.client.ExchangeResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MarriageIntakePageTest extends BaseWicketTest {

    /**
     * WicketTester bypasses the Spring Security HTTP filter chain, so this test renders the
     * page directly. The {@code @WithMockUser} annotation establishes an authenticated
     * Spring Security context, making the intent explicit: this page is for logged-in citizens.
     */
    @Test
    @WithMockUser(username = "999990007")
    void testRender() {
        tester.startPage(MarriageIntakePage.class);
        tester.assertRenderedPage(MarriageIntakePage.class);
    }

    @Test
    @WithMockUser(username = "999990007")
    void externeLinksOpenenInNieuwVensterEnMeldenDatAanSchermlezers() {
        tester.startPage(MarriageIntakePage.class);

        List<org.jsoup.nodes.Element> links = org.jsoup.Jsoup.parse(tester.getLastResponseAsString())
                .select("a.rd-link-extern");
        assertThat(links).extracting(link -> link.attr("href")).containsExactlyInAnyOrder(
                "https://www.rotterdam.nl/trouwen-en-geregistreerd-partnerschap",
                "https://www.bureauwbtv.nl/tolk-vertaler-zoeken/");
        assertThat(links).allSatisfy(link -> {
            assertThat(link.attr("target")).isEqualTo("_blank");
            assertThat(link.attr("rel")).isEqualTo("noopener noreferrer");
            assertThat(link.select(".visually-hidden").text()).isEqualTo("(opent in nieuw venster)");
        });
    }

    @Test
    @WithMockUser(username = "999990007")
    void registratieEnCeremoniekeuzeHebbenEigenKaartZonderOmvattendeRand() {
        tester.startPage(MarriageIntakePage.class);

        String html = tester.getLastResponseAsString();
        assertThat(html)
                .contains("rd-intake-content--unbordered")
                .contains("rd-intake-step-layout--first-step")
                .contains("rd-ceremonie-kaart");
        assertThat(html.split("class=\"rd-card", -1)).hasSize(4);
    }

    /**
     * Snel meerdere keren klikken op een ceremonieknop mag maar één verzoek versturen (issue #177).
     */
    @Test
    @WithMockUser(username = "999990007")
    void formulierWordtMaarEenKeerVerstuurd() {
        tester.startPage(MarriageIntakePage.class);

        String html = tester.getLastResponseAsString();
        assertThat(html).containsPattern("<form[^>]*data-eenmaal-versturen");
        assertThat(html).contains("eenmaal-versturen");

        tester.startResourceReference(new PackageResourceReference(MarriageIntakePage.class, "eenmaal-versturen.js"));
        assertThat(tester.getLastResponseAsString()).contains("data-eenmaal-versturen");
    }

    /**
     * De namen en kenmerken van de ceremonie komen uit de database.
     */
    @Test
    @WithMockUser(username = "999990007")
    void toontDeNieuweNamenEnKenmerkenVanDeCeremonie() {
        tester.startPage(MarriageIntakePage.class);

        String html = tester.getLastResponseAsString();
        assertThat(html)
                .contains("Gratis")
                .contains("U kiest een datum op een maandagochtend.")
                .contains("De ceremonie is in de Felicitatiezaal in het stadhuis.")
                .contains("U neemt 2 getuigen mee. Andere gasten kunnen niet komen.")
                .contains("De gemeente kiest de trouwambtenaar.")
                .contains("De trouwambtenaar houdt geen toespraak.")
                .contains("De ceremonie duurt 10 minuten.")
                .contains("Eenvoudig")
                .contains("U kiest zelf een datum uit de beschikbare data.")
                .contains("Er mogen maximaal 16 mensen bij zijn, u en uw partner meegeteld.")
                .contains("De trouwambtenaar houdt een toespraak.")
                .contains("De ceremonie duurt 15 minuten.")
                .contains("Standaard")
                .contains("U kiest een trouwzaal in het stadhuis of een eigen locatie.")
                .contains("Hoeveel mensen er mogen komen, hangt af van de locatie.")
                .contains("U mag aangeven welke trouwambtenaar u wilt.")
                .contains("De ceremonie duurt 30 minuten tot 1 uur.")
                .doesNotContain("Middelgroot", "Groot");
        assertThat(html.split("rd-price-badge-prefix", -1)).hasSize(4);
    }

    /**
     * De inleidende tekst staat in één property en gebruikt {@code <br/>} voor regelafbrekingen.
     */
    @Test
    @WithMockUser(username = "999990007")
    void rendertIntroInDrieRegels() {
        tester.startPage(MarriageIntakePage.class);
        assertThat(tester.getLastResponseAsString())
                .containsPattern("Gefeliciteerd!\\s*<br/>\\s*Hier doet u")
                .containsPattern("ceremonie\\.\\s*<br/>\\s*Dat doet u");
    }

    @Test
    @WithMockUser(username = "999990007")
    void zonderTaalToontEenBegrijpelijkeMelding() {
        tester.startPage(MarriageIntakePage.class);

        RadioGroup<?> taalRadioGroup = tester.getLastRenderedPage().visitChildren(RadioGroup.class,
                (RadioGroup<?> group, IVisit<RadioGroup<?>> visit) -> {
                    if ("taalGroup".equals(group.getParent().getId())) {
                        visit.stop(group);
                    }
                });
        taalRadioGroup.inputChanged();
        taalRadioGroup.validate();

        assertThat(taalRadioGroup.getFeedbackMessages().first().getMessage().toString())
                .isEqualTo("Kies de taal van de ceremonie.");
    }

    /**
     * De Stencil-iconen lezen de CSP-nonce uit {@code <meta name="csp-nonce">} voor hun eigen
     * {@code <style>}-blokken; zonder die tag blokkeert de browser ze.
     */
    @Test
    @WithMockUser(username = "999990007")
    void rendertCspNonceMetaTagVoorStencilIconen() {
        tester.startPage(MarriageIntakePage.class);
        assertThat(tester.getLastResponseAsString()).containsPattern("<meta name=\"csp-nonce\" content=\"[^\"]+\"");
    }

    /**
     * Verifies that an unauthenticated HTTP request to the home page is redirected to the
     * citizen login page ({@code /inloggen}). This test exercises the real Spring Security
     * filter chain, unlike the WicketTester-based test above.
     */
    @Test
    void unauthenticatedRequestRedirectsToLogin() {
        ExchangeResult response = restTestClient().get().uri("/").exchange().returnResult();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.FOUND);
        assertThat(response.getResponseHeaders().getLocation()).hasPath("/inloggen");
    }
}
