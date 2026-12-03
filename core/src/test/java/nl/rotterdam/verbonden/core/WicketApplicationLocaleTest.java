package nl.rotterdam.verbonden.core;

import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.Session;
import org.apache.wicket.protocol.http.servlet.ServletWebRequest;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class WicketApplicationLocaleTest extends BaseWicketTest {

    @Test
    void nieuweSessie_isNederlands_ookBijEngelseBrowser() {
        tester.getRequest().setLocale(Locale.US);

        Session session = application.newSession(new ServletWebRequest(tester.getRequest(), ""),
                tester.getRequestCycle().getResponse());

        assertThat(session.getLocale()).isEqualTo(WicketApplication.NEDERLANDS);
    }
}
