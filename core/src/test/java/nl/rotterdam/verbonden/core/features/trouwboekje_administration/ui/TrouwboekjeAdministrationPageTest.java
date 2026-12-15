package nl.rotterdam.verbonden.core.features.trouwboekje_administration.ui;

import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.application.TrouwboekjeAdministrationService;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.CreateTrouwboekjeDto;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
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

    private void maakTrouwboekje(String naam, String afbeelding) {
        trouwboekjeAdministrationService.create(new CreateTrouwboekjeDto(
                naam, null, afbeelding, new Bedrag(new BigDecimal("40.50")), null, null));
    }
}
