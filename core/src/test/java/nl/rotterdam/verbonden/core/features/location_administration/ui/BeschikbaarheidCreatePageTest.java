package nl.rotterdam.verbonden.core.features.location_administration.ui;

import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@WithMockUser(username = "beheerder", roles = Roles.BEHEER)
class BeschikbaarheidCreatePageTest extends BaseWicketTest {

    @Autowired
    private InstelbareKlok klok;

    @AfterEach
    void zetKlokTerug() {
        klok.zetTerug();
    }

    @Test
    void nieuweBeschikbaarheid_geldtStandaardVoorHetHuidigeJaar() {
        klok.zetOp(LocalDate.of(2027, 3, 15));

        tester.startPage(BeschikbaarheidCreatePage.class, new PageParameters().add("locatieId", 1));

        tester.assertRenderedPage(BeschikbaarheidCreatePage.class);
        assertThat(tester.getLastResponseAsString())
                .contains("value=\"2027-01-01\"", "value=\"2027-12-31\"")
                .doesNotContain("2026-");
    }
}
