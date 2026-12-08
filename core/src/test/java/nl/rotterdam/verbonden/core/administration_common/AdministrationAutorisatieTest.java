package nl.rotterdam.verbonden.core.administration_common;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import nl.rotterdam.verbonden.core.features.babs_administration.ui.BabsAdministrationPage;
import nl.rotterdam.verbonden.core.features.babs_administration.ui.BabsCreatePage;
import nl.rotterdam.verbonden.core.features.betaling_administration.ui.BetalingAdministrationPage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierAdministrationPage;
import nl.rotterdam.verbonden.core.features.dossier_audit.ui.AuditAdministrationPage;
import nl.rotterdam.verbonden.core.features.location_administration.ui.LocationAdministrationPage;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.ui.MarriageTypeAdministrationPage;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.ui.TrouwboekjeAdministrationPage;
import nl.rotterdam.verbonden.core.features.trouwlijst_administration.ui.TrouwlijstAdministrationPage;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.apache.wicket.authorization.IAuthorizationStrategy;
import org.apache.wicket.util.tester.TagTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.ExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Bewaakt welke rol welke beheerpagina mag openen ({@code @AuthorizeInstantiation}). Alle beheerpagina's worden
 * automatisch gevonden, zodat ook een nieuwe pagina tegen elke rol uit {@link Roles} getest wordt.
 */
@Transactional
class AdministrationAutorisatieTest extends BaseWicketTest {

    private static final List<Class<?>> BEHEER_PAGINAS = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("nl.rotterdam.verbonden.core")
            .stream()
            .filter(c -> c.isAssignableTo(AdministrationBasePage.class))
            .filter(c -> !c.isAssignableTo(AdministrationErrorPage.class))
            .filter(c -> !c.getModifiers().contains(JavaModifier.ABSTRACT))
            .map(JavaClass::reflect)
            .toList();

    /** Packages van het beheer van stamgegevens: alleen voor {@code BEHEER} en {@code SUPERUSER}. */
    private static final Set<String> STAMGEGEVENS_PACKAGES = Set.of(
            LocationAdministrationPage.class.getPackageName(),
            MarriageTypeAdministrationPage.class.getPackageName(),
            TrouwboekjeAdministrationPage.class.getPackageName());

    private static final Pattern MENU_ITEM_TITLE = Pattern.compile("<a [^>]*title=\"([^\"]+)\"");

    @AfterEach
    void logUit() {
        SecurityContextHolder.clearContext();
    }

    static Stream<Arguments> paginaEnRol() {
        return BEHEER_PAGINAS.stream()
                .flatMap(pagina -> Roles.ALLE.stream().map(rol -> Arguments.of(pagina, rol)));
    }

    /** Alle rollen behalve BABS en AUDIT. */
    static Stream<String> medewerkersrollen() {
        return Roles.ALLE.stream().filter(rol -> !rol.equals(Roles.BABS) && !rol.equals(Roles.AUDIT));
    }

    static Stream<String> alleRollen() {
        return Roles.ALLE.stream();
    }

    static Stream<Class<?>> beheerPaginas() {
        return BEHEER_PAGINAS.stream();
    }

    @Test
    void vindtDeBeheerpaginas() {
        assertThat(BEHEER_PAGINAS).contains(BabsAdministrationPage.class, DossierAdministrationPage.class);
    }

    /**
     * Het auditlog is alleen voor AUDIT, en AUDIT mag verder niets. De startpagina is voor iedere andere rol; het
     * beheer van stamgegevens alleen voor BEHEER en SUPERUSER; alle andere beheerpagina's voor iedere rol behalve
     * BABS.
     */
    @ParameterizedTest(name = "{0} met rol {1}")
    @MethodSource("paginaEnRol")
    void elkeRolMagBijDeVoorHaarBedoeldePaginas(Class<?> pagina, String rol) {
        alsGebruikerMetRol(rol);

        boolean verwacht = verwachtToegang(pagina, rol);
        assertThat(magOpenen(pagina)).isEqualTo(verwacht);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beheerPaginas")
    void zonderMedewerkersrolGeenToegang(Class<?> pagina) {
        alsGebruikerMetRol("BURGER");

        assertThat(magOpenen(pagina)).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beheerPaginas")
    void zonderRolGeenToegang(Class<?> pagina) {
        assertThat(magOpenen(pagina)).isFalse();
    }

    /** Anders kan de toegang-geweigerd-pagina zelf niet getoond worden. */
    @Test
    void foutpaginasZijnVoorIedereen() {
        alsGebruikerMetRol("BURGER");

        assertThat(magOpenen(AdministrationErrorPage.class)).isTrue();
        assertThat(magOpenen(AdministrationAccessDeniedPage.class)).isTrue();
        assertThat(magOpenen(AdministrationInternalErrorPage.class)).isTrue();
        assertThat(magOpenen(AdministrationPageExpiredPage.class)).isTrue();
    }

    @Test
    void babsZietDeStartpagina() {
        alsGebruikerMetRol(Roles.BABS);

        tester.startPage(BabsAdministrationPage.class);

        tester.assertRenderedPage(BabsAdministrationPage.class);
    }

    @Test
    void babsZietGeenLinksEnActiesVoorBeheer() {
        alsGebruikerMetRol(Roles.BABS);

        tester.startPage(BabsAdministrationPage.class);

        tester.assertInvisible(pad("nieuwBabsLink"));
        assertThat(tester.getLastResponseAsString()).doesNotContain("Acties");
        assertThat(menuItems()).containsExactly("BABS");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("medewerkersrollen")
    void medewerkerZietAlleLinksEnActies(String rol) {
        alsGebruikerMetRol(rol);

        tester.startPage(BabsAdministrationPage.class);

        tester.assertVisible(pad("nieuwBabsLink"));
        assertThat(tester.getLastResponseAsString()).contains("Acties");

        List<String> verwachteMenuItems = Stream.of(
                        Map.entry("BABS", BabsAdministrationPage.class),
                        Map.entry("Trouwlocaties", LocationAdministrationPage.class),
                        Map.entry("Huwelijkstypen", MarriageTypeAdministrationPage.class),
                        Map.entry("Dossiers", DossierAdministrationPage.class),
                        Map.entry("Betalingen", BetalingAdministrationPage.class),
                        Map.entry("Trouwboekjes", TrouwboekjeAdministrationPage.class),
                        Map.entry("Trouwlijst", TrouwlijstAdministrationPage.class),
                        Map.entry("Auditlog", AuditAdministrationPage.class))
                .filter(item -> verwachtToegang(item.getValue(), rol))
                .map(Map.Entry::getKey)
                .toList();
        assertThat(menuItems()).containsExactlyElementsOf(verwachteMenuItems);
    }

    @Test
    void babsKrijgtToegangGeweigerdOpAndereBeheerpagina() {
        alsGebruikerMetRol(Roles.BABS);
        // Laat de exception door de exception mapper afhandelen, zoals in productie
        tester.setExposeExceptions(false);

        tester.executeUrl("beheer/babs/nieuw");

        // Welke variant van de foutpagina (beheer of burger) de mapper kiest, test AdministrationErrorPageTest:
        // WicketTester zet /context/servlet voor het pad, waardoor dit request niet als /beheer-request telt.
        assertThat(tester.getLastResponse().getStatus()).isEqualTo(403);
        assertThat(tester.getLastRenderedPage()).isNotInstanceOf(BabsCreatePage.class);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("medewerkersrollen")
    void medewerkerZietBeheerpagina(String rol) {
        alsGebruikerMetRol(rol);

        tester.startPage(DossierAdministrationPage.class);

        tester.assertRenderedPage(DossierAdministrationPage.class);
    }

    @Test
    void babsMagDossierJsonNietOpvragen() {
        alsGebruikerMetRol(Roles.BABS);

        tester.executeUrl("beheer/dossiers/" + UUID.randomUUID() + "/json");

        assertThat(tester.getLastResponse().getStatus()).isEqualTo(403);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("medewerkersrollen")
    void medewerkerMagDossierJsonOpvragen(String rol) {
        alsGebruikerMetRol(rol);

        tester.executeUrl("beheer/dossiers/" + UUID.randomUUID() + "/json");

        // Toegang toegestaan; het dossier bestaat alleen niet
        assertThat(tester.getLastResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void auditorZietAlleenHetAuditlog() {
        alsGebruikerMetRol(Roles.AUDIT);

        tester.startPage(AuditAdministrationPage.class);

        tester.assertRenderedPage(AuditAdministrationPage.class);
        assertThat(menuItems()).containsExactly("Auditlog");
    }

    @Test
    void auditorMagDossierJsonNietOpvragen() {
        alsGebruikerMetRol(Roles.AUDIT);

        tester.executeUrl("beheer/dossiers/" + UUID.randomUUID() + "/json");

        assertThat(tester.getLastResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void auditorKrijgtToegangGeweigerdOpDossier() {
        alsGebruikerMetRol(Roles.AUDIT);
        tester.setExposeExceptions(false);

        tester.executeUrl("beheer/dossiers/" + UUID.randomUUID());

        assertThat(tester.getLastResponse().getStatus()).isEqualTo(403);
    }

    /** Na het inloggen komt iedereen op /beheer: de eerste pagina die hij mag openen. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("alleRollen")
    void startpaginaStuurtDoorNaarEerstePaginaVoorDeRol(String rol) {
        alsGebruikerMetRol(rol);

        tester.startPage(BeheerStartPage.class);

        tester.assertRenderedPage(rol.equals(Roles.AUDIT) ? AuditAdministrationPage.class
                : BabsAdministrationPage.class);
    }

    @Test
    void startpaginaZonderMedewerkersrolGeenToegang() {
        alsGebruikerMetRol("BURGER");

        assertThat(magOpenen(BeheerStartPage.class)).isFalse();
    }

    /** Spring Security dwingt nog steeds inloggen af; de rollen controleert Wicket. */
    @Test
    void nietIngelogdGaatNaarInlogpagina() {
        RestTestClient client = restTestClient();
        ExchangeResult redirect = client.get().uri("/beheer").exchange().returnResult();
        assertThat(redirect.getStatus()).isEqualTo(HttpStatus.FOUND);
        assertThat(redirect.getResponseHeaders().getLocation()).hasPath("/login");

        EntityExchangeResult<String> response = client.get().uri("/login").exchange().returnResult(String.class);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(response.getResponseBody()).contains("action=\"/login\"");
    }

    private boolean magOpenen(Class<?> pagina) {
        IAuthorizationStrategy strategy = application.getSecuritySettings().getAuthorizationStrategy();
        return strategy.isInstantiationAuthorized(pagina.asSubclass(org.apache.wicket.Page.class));
    }

    /** De labels van de menu-items in de zijbalk, in volgorde; tekst elders op de pagina telt niet mee. */
    private List<String> menuItems() {
        TagTester navigatie = TagTester.createTagByAttribute(
                tester.getLastResponseAsString(), "aria-label", "Beheernavigatie");
        return MENU_ITEM_TITLE.matcher(navigatie.getValue()).results()
                .map(match -> match.group(1))
                .toList();
    }

    private static boolean verwachtToegang(Class<?> pagina, String rol) {
        if (pagina.getPackageName().equals(AuditAdministrationPage.class.getPackageName())) {
            return rol.equals(Roles.AUDIT);
        }
        if (rol.equals(Roles.AUDIT)) {
            return false;
        }
        if (pagina == BabsAdministrationPage.class) {
            return true;
        }
        if (STAMGEGEVENS_PACKAGES.contains(pagina.getPackageName())) {
            return rol.equals(Roles.BEHEER) || rol.equals(Roles.SUPERUSER);
        }
        if (pagina == TrouwlijstAdministrationPage.class) {
            return rol.equals(Roles.BEHEER) || rol.equals(Roles.SUPERUSER) || rol.equals(Roles.PLANNER);
        }
        return !rol.equals(Roles.BABS);
    }

    private static void alsGebruikerMetRol(String rol) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "medewerker", null, List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
    }
}
