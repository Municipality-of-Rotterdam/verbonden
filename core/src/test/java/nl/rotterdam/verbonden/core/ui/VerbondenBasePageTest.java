package nl.rotterdam.verbonden.core.ui;

import nl.rotterdam.verbonden.core.burger_common.BurgerInternalErrorPage;
import nl.rotterdam.verbonden.core.features.babs_administration.ui.BabsAdministrationPage;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.util.tester.TagTester;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Het thema van de gemeente zit al in de HTML die de server stuurt, voor beheer- en burgerpagina's.
 */
class VerbondenBasePageTest extends BaseWicketTest {

    @Test
    @WithMockUser(roles = Roles.BEHEER)
    void beheerpaginaHeeftHetThemaOpHtml() {
        tester.startPage(BabsAdministrationPage.class);

        assertThemaOpHtml();
    }

    @Test
    @WithMockUser(username = "999990007", roles = "BURGER")
    void burgerpaginaHeeftHetThemaOpHtml() {
        tester.startPage(BurgerInternalErrorPage.class);

        assertThemaOpHtml();
    }

    private void assertThemaOpHtml() {
        TagTester html = TagTester.createTagByName(tester.getLastResponseAsString(), "html");
        assertThat(html.getAttribute("class").split(" ")).contains("rods-theme");
        assertThat(tester.getLastResponseAsString())
                .contains("NldsRotterdamDesignSystemThemeCssReference");
    }
}
