package nl.rotterdam.verbonden.core.features.trouwboekje_administration.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.application.TrouwboekjeAdministrationService;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.CreateTrouwboekjeDto;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.ListTrouwboekjeDto;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.Component;
import org.apache.wicket.util.visit.IVisit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class TrouwboekjeAdministrationPageTest extends BaseWicketTest {

    @Autowired
    private TrouwboekjeAdministrationService trouwboekjeAdministrationService;

    @Test
    void toontIconenVoorBewerkenEnVerwijderen() {
        trouwboekjeAdministrationService.create(new CreateTrouwboekjeDto(
                "Linnen trouwboekje", "Met linnen kaft", null, new Bedrag(new BigDecimal("42.50")), null, null));

        tester.startPage(TrouwboekjeAdministrationPage.class);

        assertThat(tester.getLastResponseAsString())
                .contains("aria-label=\"Bewerken\"")
                .contains("aria-label=\"Verwijderen\"")
                .contains("title=\"Bewerken\"")
                .contains("title=\"Verwijderen\"")
                .contains("rods-icon-edit")
                .contains("rods-icon-trash")
                .doesNotContain(">Bewerken</a>", ">Verwijderen</a>");
    }

    /**
     * Een afbeelding met een pad binnen de applicatie (bijv. {@code /trouwboekjes/rood.webp}) krijgt het context path
     * ervoor; een volledige URL en een pad waar het context path al in staat, blijven zoals ze zijn.
     */
    @Test
    void afbeeldingMetPadBinnenDeApplicatieKrijgtHetContextPath() {
        tester.startPage(TrouwboekjeAdministrationPage.class);
        String contextPath = tester.getRequest().getContextPath();
        assertThat(contextPath).isNotEmpty();
        maakTrouwboekje("Rood", "/trouwboekjes/rood.webp");
        maakTrouwboekje("Zwart", contextPath + "/trouwboekjes/zwart.webp");
        maakTrouwboekje("Wit", "https://example.org/wit.webp");

        tester.startPage(TrouwboekjeAdministrationPage.class);

        assertThat(tester.getLastResponseAsString())
                .contains("src=\"" + contextPath + "/trouwboekjes/rood.webp\"")
                .contains("src=\"" + contextPath + "/trouwboekjes/zwart.webp\"")
                .doesNotContain(contextPath + contextPath)
                .contains("src=\"https://example.org/wit.webp\"");
    }

    /**
     * Een verwijderd trouwboekje kan een burger niet meer kiezen, maar staat nog wel in het beheer. Het beheer laat
     * zien dat het verwijderd is en biedt herstellen aan in plaats van verwijderen.
     */
    @Test
    void verwijderdTrouwboekjeStaatAlsVerwijderdInDeLijstMetHerstellenInPlaatsVanVerwijderen() {
        long verwijderd = maakTrouwboekje("Verwijderd boekje", null);
        maakTrouwboekje("Actief boekje", null);
        trouwboekjeAdministrationService.delete(verwijderd);

        tester.startPage(TrouwboekjeAdministrationPage.class);

        assertThat(tester.getLastResponseAsString())
                .contains(">Verwijderd<")
                .contains("aria-label=\"Herstellen\"")
                .contains("rods-icon-renew");
        assertThat(knopVoor("Verwijderd boekje", "herstelLink").isVisibleInHierarchy()).isTrue();
        assertThat(knopVoor("Verwijderd boekje", "verwijderLink").isVisibleInHierarchy()).isFalse();
        assertThat(knopVoor("Actief boekje", "herstelLink").isVisibleInHierarchy()).isFalse();
        assertThat(knopVoor("Actief boekje", "verwijderLink").isVisibleInHierarchy()).isTrue();
        assertPaginaSerialiseerbaar();
    }

    @Test
    void herstellenMaaktEenVerwijderdTrouwboekjeWeerActief() {
        long id = maakTrouwboekje("Hersteld boekje", null);
        trouwboekjeAdministrationService.delete(id);
        tester.startPage(TrouwboekjeAdministrationPage.class);

        tester.executeAjaxEvent(knopVoor("Hersteld boekje", "herstelLink"), "click");

        tester.assertRenderedPage(TrouwboekjeAdministrationPage.class);
        assertThat(trouwboekje("Hersteld boekje").verwijderd()).isFalse();
        assertThat(tester.getLastResponseAsString()).contains("Trouwboekje Hersteld boekje is hersteld.");
        assertThat(knopVoor("Hersteld boekje", "verwijderLink").isVisibleInHierarchy()).isTrue();
        assertThat(knopVoor("Hersteld boekje", "herstelLink").isVisibleInHierarchy()).isFalse();
    }

    @Test
    void verwijderenMarkeertHetTrouwboekjeAlsVerwijderd() {
        maakTrouwboekje("Te verwijderen boekje", null);
        tester.startPage(TrouwboekjeAdministrationPage.class);

        tester.executeAjaxEvent(knopVoor("Te verwijderen boekje", "verwijderLink"), "click");

        tester.assertRenderedPage(TrouwboekjeAdministrationPage.class);
        assertThat(trouwboekje("Te verwijderen boekje").verwijderd()).isTrue();
        assertThat(knopVoor("Te verwijderen boekje", "herstelLink").isVisibleInHierarchy()).isTrue();
    }

    /** De knop met deze wicket:id in de rij van het trouwboekje met deze naam, op de laatst getoonde pagina. */
    private Component knopVoor(String naam, String knopId) {
        Component knop = tester.getLastRenderedPage().visitChildren((Component c, IVisit<Component> visit) -> {
            if (c.getId().equals(knopId)
                    && c.getParent().getDefaultModelObject() instanceof ListTrouwboekjeDto dto
                    && dto.naam().equals(naam)) {
                visit.stop(c);
            }
        });
        assertThat(knop).as("knop %s voor %s", knopId, naam).isNotNull();
        return knop;
    }

    private ListTrouwboekjeDto trouwboekje(String naam) {
        return trouwboekjeAdministrationService.findAll().stream()
                .filter(dto -> dto.naam().equals(naam))
                .findFirst()
                .orElseThrow();
    }

    private long maakTrouwboekje(String naam, String afbeelding) {
        return trouwboekjeAdministrationService.create(new CreateTrouwboekjeDto(
                naam, null, afbeelding, new Bedrag(new BigDecimal("40.50")), null, null));
    }
}
