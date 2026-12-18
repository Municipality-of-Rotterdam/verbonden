package nl.rotterdam.verbonden.core;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.administration_common.AdministrationErrorPage;
import nl.rotterdam.verbonden.core.burger_common.BurgerErrorPage;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.core.request.handler.BookmarkablePageRequestHandler;
import org.apache.wicket.core.request.handler.PageProvider;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.request.Url;
import org.apache.wicket.request.component.IRequestablePage;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Elke bookmarkable pagina is gemount in {@link WicketApplication}. Zonder {@code mountPage} valt een pagina onder
 * {@code /wicket/bookmarkable/...}: een beheerpagina valt dan buiten de beheerbeveiliging op {@code /beheer/**} en
 * geeft een medewerker een 403. WicketTester merkt dat niet, omdat die de beveiligingsfilters overslaat.
 *
 * <p>Foutpagina's tellen niet mee: Wicket toont ze op de URL van het mislukte request.
 */
class PaginaMountTest extends BaseWicketTest {

    /** Waarden voor de placeholders in de mount-paden, zodat een mount met verplichte parameters matcht. */
    private static final PageParameters PLACEHOLDERS = new PageParameters()
            .add("dossierId", "1")
            .add("id", "1")
            .add("locatieId", "1")
            .add("volgorde", "1")
            .add("mailId", "1")
            .add("betalingskenmerk", "1");

    @Test
    void elkeBookmarkablePagina_isGemount_beheerpaginasOnderBeheer() {
        List<String> fouten = new ArrayList<>();
        for (Class<? extends IRequestablePage> pagina : bookmarkablePaginas()) {
            String url = urlVan(pagina).toString();
            if (url.startsWith("wicket/")) {
                fouten.add(pagina.getSimpleName() + " is niet gemount (" + url + "): voeg mountPage toe in "
                        + "WicketApplication, of een placeholder aan PLACEHOLDERS in deze test");
            } else if (AdministrationBasePage.class.isAssignableFrom(pagina) && !url.startsWith("beheer")) {
                fouten.add(pagina.getSimpleName() + " is een beheerpagina buiten /beheer: " + url);
            }
        }
        assertThat(fouten).isEmpty();
    }

    private Url urlVan(Class<? extends IRequestablePage> pagina) {
        return application.getRootRequestMapper()
                .mapHandler(new BookmarkablePageRequestHandler(new PageProvider(pagina, PLACEHOLDERS)));
    }

    @SuppressWarnings("unchecked")
    private static List<Class<? extends IRequestablePage>> bookmarkablePaginas() {
        List<Class<? extends IRequestablePage>> paginas = new ArrayList<>();
        for (JavaClass javaClass : new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackagesOf(PaginaMountTest.class)) {
            if (javaClass.isAssignableTo(WebPage.class)
                    && !javaClass.getModifiers().contains(JavaModifier.ABSTRACT)
                    && !javaClass.isAssignableTo(BurgerErrorPage.class)
                    && !javaClass.isAssignableTo(AdministrationErrorPage.class)) {
                Class<?> klasse = javaClass.reflect();
                if (isBookmarkable(klasse)) {
                    paginas.add((Class<? extends IRequestablePage>) klasse);
                }
            }
        }
        assertThat(paginas).as("gevonden pagina's").isNotEmpty();
        return paginas;
    }

    /** Wicket kan de pagina via een URL maken: een publieke constructor zonder argumenten of met PageParameters. */
    private static boolean isBookmarkable(Class<?> klasse) {
        if (!Modifier.isPublic(klasse.getModifiers())) {
            return false;
        }
        for (Constructor<?> constructor : klasse.getConstructors()) {
            Class<?>[] types = constructor.getParameterTypes();
            if (types.length == 0 || (types.length == 1 && types[0] == PageParameters.class)) {
                return true;
            }
        }
        return false;
    }
}
