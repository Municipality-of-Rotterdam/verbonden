package nl.rotterdam.verbonden.remote_local.features.testdossier;

import nl.rotterdam.verbonden.core.identity.AdapterPageMount;
import nl.rotterdam.verbonden.remote_local.features.testdossier.ui.TestdossierPage;
import org.apache.wicket.markup.html.WebPage;
import org.springframework.stereotype.Component;

/** Onder {@code /beheer}, zodat alleen een ingelogde medewerker een testdossier kan maken. */
@Component
public class TestdossierPageMount implements AdapterPageMount {

    @Override
    public String getPath() {
        return "/beheer/testdossier";
    }

    @Override
    public Class<? extends WebPage> getPageClass() {
        return TestdossierPage.class;
    }
}
