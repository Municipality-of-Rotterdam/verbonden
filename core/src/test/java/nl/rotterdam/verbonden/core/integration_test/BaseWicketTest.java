package nl.rotterdam.verbonden.core.integration_test;


import nl.rotterdam.verbonden.core.WicketApplication;
import org.apache.wicket.Component;
import org.apache.wicket.MarkupContainer;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.FormComponent;
import org.apache.wicket.util.tester.FormTester;
import org.apache.wicket.util.tester.WicketTester;
import org.apache.wicket.util.visit.IVisit;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.net.http.HttpClient;

@VerbondenIntegrationTest
public abstract class BaseWicketTest {


    @Autowired
    protected WicketApplication application;
    protected WicketTester tester;

    @LocalServerPort
    private int port;

    protected RestTestClient restTestClient() {
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        return RestTestClient.bindToServer(new JdkClientHttpRequestFactory(client))
                .baseUrl("http://localhost:" + port)
                .build();
    }

    @BeforeEach
    public void setup() {
        tester = new WicketTester(application);
    }

    protected FormTester formTester(String formId) {
        return tester.newFormTester(pad(formId));
    }

    /**
     * De laatst getoonde pagina moet serialiseerbaar zijn: Wicket bewaart pagina's in de pagestore (Infinispan). De
     * serializer logt een fout en geeft {@code null} als dat niet lukt, bijv. door een gewone lambda in een veld.
     */
    protected void assertPaginaSerialiseerbaar() {
        org.apache.wicket.Page pagina = tester.getLastRenderedPage();
        org.assertj.core.api.Assertions.assertThat(
                        application.getFrameworkSettings().getSerializer().serialize(pagina))
                .as("%s is serialiseerbaar", pagina.getClass().getSimpleName())
                .isNotNull();
    }

    /** Het pad van een component op de laatst getoonde pagina, op basis van zijn wicket:id. */
    protected String pad(String id) {
        Component component = tester.getLastRenderedPage().visitChildren(
                (Component c, IVisit<Component> visit) -> {
                    if (c.getId().equals(id)) {
                        visit.stop(c);
                    }
                });
        return component.getPageRelativePath();
    }

    /**
     * Het pad, relatief aan het formulier, van het invoerelement binnen het formulierveld met deze wicket:id.
     */
    protected String veld(String formId, String id) {
        Form<?> form = (Form<?>) tester.getComponentFromLastRenderedPage(pad(formId));
        Component veld = form.visitChildren((Component c, IVisit<Component> visit) -> {
            if (c.getId().equals(id)) {
                visit.stop(c);
            }
        });
        Component invoer = veld instanceof FormComponent<?> || !(veld instanceof MarkupContainer container)
                ? veld
                : container.visitChildren(FormComponent.class, (FormComponent<?> c, IVisit<Component> visit) -> visit.stop(c));
        if (invoer == null) {
            invoer = veld;
        }
        return invoer.getPageRelativePath().substring(form.getPageRelativePath().length() + 1);
    }
}
