package nl.rotterdam.verbonden.core;

import nl.rotterdam.verbonden.core.burger_common.BurgerAccessDeniedPage;
import nl.rotterdam.verbonden.core.burger_common.BurgerErrorPage;
import nl.rotterdam.verbonden.core.burger_common.BurgerInternalErrorPage;
import nl.rotterdam.verbonden.core.burger_common.BurgerPageExpiredPage;
import nl.rotterdam.verbonden.core.domain.PersonFullName;
import nl.rotterdam.verbonden.core.error_common.VerbondenExceptionMapper;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.ui.TrouwboekjeAdministrationPage;
import nl.rotterdam.verbonden.core.features.trouwlijst_administration.ui.TrouwlijstAdministrationPage;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.ui.TrouwboekjeCreatePage;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.ui.TrouwboekjeUpdatePage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.ExtrasPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.ControlerenPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.BetalingRetourPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.WijzigenTijdensBetalingListener;
import nl.rotterdam.verbonden.core.features.babs_administration.ui.BabsCreatePage;
import nl.rotterdam.verbonden.core.features.babs_administration.ui.BabsUpdatePage;
import nl.rotterdam.verbonden.core.administration_common.AdministrationStartPage;
import nl.rotterdam.verbonden.core.features.babs_administration.ui.BabsAdministrationPage;
import nl.rotterdam.verbonden.core.domain.BuitenlandsPersoonsnummer;
import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Postcode;
import nl.rotterdam.verbonden.core.domain.Bedrag;
import nl.rotterdam.verbonden.core.ui.BedragWicketConverter;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.BijlageOpmerkingWicketConverter;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.BuitenlandsPersoonsnummerWicketConverter;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.BurgerServiceNummerWicketConverter;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.PostcodeWicketConverter;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierAdministrationPage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierAfspraakUpdatePage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierCeremonieUpdatePage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierCreatePage;
import nl.rotterdam.verbonden.core.features.dossier_import.ui.DossierImportPage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierDetailPage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierExtrasUpdatePage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.BaliebetalingCreatePage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.BetaalmutatieCreatePage;
import nl.rotterdam.verbonden.core.features.betaling_administration.ui.BetalingAdministrationPage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierJsonResourceReference;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossiersJsonResourceReference;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierMailDetailPage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierMailCreatePage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierGetuigenUpdatePage;
import nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierPartnerUpdatePage;
import nl.rotterdam.verbonden.core.features.babs_administration.ui.PersonFullNameWicketConverter;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.domain.Telefoonnummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.EmailadresWicketConverter;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.TelefoonnummerWicketConverter;
import nl.rotterdam.verbonden.core.features.location_administration.ui.BeschikbaarheidCreatePage;
import nl.rotterdam.verbonden.core.features.location_administration.ui.BeschikbaarheidUpdatePage;
import nl.rotterdam.verbonden.core.features.location_administration.ui.LocationAdministrationPage;
import nl.rotterdam.verbonden.core.features.location_administration.ui.LocationCreatePage;
import nl.rotterdam.verbonden.core.features.location_administration.ui.LocationUpdatePage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.AanvraagStatusPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.DatumKiezenPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.LocatieKiezenPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.DeDagPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.DeGetuigenPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierUitnodigingPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.JullieGegevensPage;
import nl.rotterdam.verbonden.core.features.location_administration.ui.NietBeschikbareDagCreatePage;
import nl.rotterdam.verbonden.core.features.location_administration.ui.NietBeschikbareDagImportPage;
import nl.rotterdam.verbonden.core.features.location_administration.ui.NietBeschikbareDagUpdatePage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.MarriageIntakePage;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.ui.MarriageTypeAdministrationPage;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.ui.MarriageTypeCreatePage;
import nl.rotterdam.verbonden.core.features.marriage_type_administration.ui.MarriageTypeUpdatePage;
import nl.rotterdam.verbonden.core.identity.AdapterPageMount;
import nl.rotterdam.verbonden.core.identity.BurgerLoginPageMount;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import com.giffing.wicket.spring.boot.starter.app.WicketBootStandardWebApplication;
import org.apache.wicket.ConverterLocator;
import org.apache.wicket.IConverterLocator;
import org.apache.wicket.Page;
import org.apache.wicket.Session;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AnnotationsRoleAuthorizationStrategy;
import org.apache.wicket.markup.html.SecurePackageResourceGuard;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.request.Request;
import org.apache.wicket.request.Response;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

import static org.apache.wicket.csp.CSPDirective.*;
import static org.apache.wicket.csp.CSPDirectiveSrcValue.NONE;
import static org.apache.wicket.csp.CSPDirectiveSrcValue.SELF;

@Component
public class WicketApplication extends WicketBootStandardWebApplication {

    private final List<BurgerLoginPageMount> burgerLoginPageMounts;
    private final ObjectProvider<AdapterPageMount> adapterPageMounts;
    private final String beheerLogoutUrl;
    private final String burgerLogoutUrl;
    static final Locale NEDERLANDS = Locale.forLanguageTag("nl-NL");

    private final ObjectProvider<WicketSessionFactory> sessionFactoryProvider;
    private final CurrentUserProvider currentUserProvider;

    public WicketApplication(List<BurgerLoginPageMount> burgerLoginPageMounts,
                             ObjectProvider<AdapterPageMount> adapterPageMounts,
                             @Value("${verbonden.logout.beheer-url}") String beheerLogoutUrl,
                             @Value("${verbonden.logout.burger-url}") String burgerLogoutUrl,
                             ObjectProvider<WicketSessionFactory> sessionFactoryProvider,
                             CurrentUserProvider currentUserProvider) {
        this.burgerLoginPageMounts = burgerLoginPageMounts;
        this.adapterPageMounts = adapterPageMounts;
        this.beheerLogoutUrl = beheerLogoutUrl;
        this.burgerLogoutUrl = burgerLogoutUrl;
        this.sessionFactoryProvider = sessionFactoryProvider;
        this.currentUserProvider = currentUserProvider;
    }

    public static WicketApplication get() {
        return (WicketApplication) WebApplication.get();
    }

    /** URL van de Uitloggen-link op beheerpagina's ({@code verbonden.logout.beheer-url}). */
    public String getBeheerLogoutUrl() {
        return beheerLogoutUrl;
    }

    /** URL van de Uitloggen-link op burgerpagina's ({@code verbonden.logout.burger-url}). */
    public String getBurgerLogoutUrl() {
        return burgerLogoutUrl;
    }

    @Override
    protected IConverterLocator newConverterLocator() {
        ConverterLocator locator = (ConverterLocator) super.newConverterLocator();
        locator.set(Bedrag.class, new BedragWicketConverter());
        locator.set(LocalDate.class, new LocalDateWicketConverter());
        locator.set(LocalTime.class, new LocalTimeWicketConverter());
        locator.set(PersonFullName.class, new PersonFullNameWicketConverter());
        locator.set(Telefoonnummer.class, new TelefoonnummerWicketConverter());
        locator.set(Emailadres.class, new EmailadresWicketConverter());
        locator.set(BurgerServiceNummer.class, new BurgerServiceNummerWicketConverter());
        locator.set(BuitenlandsPersoonsnummer.class, new BuitenlandsPersoonsnummerWicketConverter());
        locator.set(Postcode.class, new PostcodeWicketConverter());
        locator.set(BijlageOpmerking.class, new BijlageOpmerkingWicketConverter());
        return locator;
    }

    /**
     * Delegeert naar een {@link WicketSessionFactory}-bean als een adapter-module die aanbiedt. De applicatie is
     * alleen in het Nederlands; daarom krijgt elke sessie de Nederlandse locale, ongeacht de taal van de browser.
     * Zo zijn ook de meldingen van Wicket zelf (zoals "Veld '...' is verplicht.") en getalnotaties Nederlands.
     */
    @Override
    public Session newSession(Request request, Response response) {
        WicketSessionFactory sessionFactory = sessionFactoryProvider.getIfAvailable();
        Session session = sessionFactory != null
                ? sessionFactory.newSession(request, response)
                : super.newSession(request, response);
        session.setLocale(NEDERLANDS);
        return session;
    }

    @Override
    public Class<? extends Page> getHomePage() {
        return MarriageIntakePage.class;
    }

    @Override
    public void init() {
        super.init();
        getMarkupSettings().setStripWicketTags(true);

        getApplicationSettings().setInternalErrorPage(BurgerInternalErrorPage.class);
        getApplicationSettings().setPageExpiredErrorPage(BurgerPageExpiredPage.class);
        getApplicationSettings().setAccessDeniedPage(BurgerAccessDeniedPage.class);
        // @AuthorizeInstantiation/@AuthorizeResource controleren tegen de rollen van de ingelogde gebruiker
        getSecuritySettings().setAuthorizationStrategy(new AnnotationsRoleAuthorizationStrategy(
                roles -> roles.stream().anyMatch(currentUserProvider.getCurrentUser()::hasRole)));
        // Kiest bij een /beheer-request de beheervariant van bovenstaande foutpagina's
        setExceptionMapperProvider(VerbondenExceptionMapper::new);
        // Een wijziging tijdens een lopende betaling: naar de wachtpagina in plaats van een foutpagina
        getRequestCycleListeners().add(new WijzigenTijdensBetalingListener());

        // Wicket staat webp standaard niet toe als package resource (avif wel); nodig voor o.a. de foto's
        // op de keuzekaarten van DeDagPage, die naast marriage-intake.css staan.
        if (getResourceSettings().getPackageResourceGuard() instanceof SecurePackageResourceGuard guard) {
            guard.addPattern("+*.webp");
        }

        // Extend Wicket's default blocking CSP to allow data: images (needed for QR codes)
        // and style-src 'self'. Wicket's internalInit() already calls reportBack(), so
        // we must NOT call it here again — doing so causes an IllegalArgumentException
        // ("report-uri directive can only contain one URI") in tests and at runtime.
        getCspSettings().blocking()
                .add(STYLE_SRC, SELF)
                .add(IMG_SRC, "data:")
                .add(FRAME_ANCESTORS, NONE);

        for (BurgerLoginPageMount mount : burgerLoginPageMounts) {
            mountPage(mount.getPath(), mount.getPageClass());
        }
        // Optioneel: alleen remote-local biedt nu zulke pagina's aan
        adapterPageMounts.orderedStream().forEach(mount -> mountPage(mount.getPath(), mount.getPageClass()));
        mountPage("/error", BurgerErrorPage.class);
        mountPage("/beheer/huwelijkstypen", MarriageTypeAdministrationPage.class);
        mountPage("/beheer/huwelijkstypen/nieuw", MarriageTypeCreatePage.class);
        mountPage("/beheer/huwelijkstypen/${id}", MarriageTypeUpdatePage.class);
        mountPage("/beheer", AdministrationStartPage.class);
        mountPage("/beheer/babs", BabsAdministrationPage.class);
        mountPage("/beheer/babs/nieuw", BabsCreatePage.class);
        mountPage("/beheer/babs/${id}", BabsUpdatePage.class);

        mountPage("/beheer/locaties", LocationAdministrationPage.class);
        mountPage("/beheer/locaties/nieuw", LocationCreatePage.class);
        mountPage("/beheer/locaties/${id}", LocationUpdatePage.class);
        mountPage("/beheer/locaties/${locatieId}/beschikbaarheden/nieuw", BeschikbaarheidCreatePage.class);
        mountPage("/beheer/locaties/${locatieId}/beschikbaarheden/${id}", BeschikbaarheidUpdatePage.class);

        mountPage("/mijn-dag/${dossierId}", MarriageIntakePage.class);
        mountPage("/mijn-dag/${dossierId}/uitnodiging", DossierUitnodigingPage.class);
        mountPage("/mijn-dag/${dossierId}/de-dag", DeDagPage.class);
        mountPage("/mijn-dag/${dossierId}/de-dag/datum-kiezen", DatumKiezenPage.class);
        mountPage("/mijn-dag/${dossierId}/de-dag/locatie-kiezen", LocatieKiezenPage.class);
        mountPage("/mijn-dag/${dossierId}/jullie-gegevens", JullieGegevensPage.class);
        mountPage("/mijn-dag/${dossierId}/de-getuigen", DeGetuigenPage.class);
        mountPage("/mijn-dag/${dossierId}/extras", ExtrasPage.class);
        mountPage("/mijn-dag/${dossierId}/controleren", ControlerenPage.class);
        mountPage("/mijn-dag/${dossierId}/betaling-retour", BetalingRetourPage.class);
        mountPage("/mijn-dag/${dossierId}/aanvraag", AanvraagStatusPage.class);
        mountPage("/beheer/dossiers", DossierAdministrationPage.class);
        mountPage("/beheer/dossiers/nieuw", DossierCreatePage.class);
        mountPage("/beheer/dossiers/import", DossierImportPage.class);
        mountPage("/beheer/dossiers/${dossierId}", DossierDetailPage.class);
        mountPage("/beheer/dossiers/${dossierId}/ceremonie", DossierCeremonieUpdatePage.class);
        mountPage("/beheer/dossiers/${dossierId}/datum", DossierAfspraakUpdatePage.class);
        mountPage("/beheer/dossiers/${dossierId}/partners/${volgorde}", DossierPartnerUpdatePage.class);
        mountPage("/beheer/dossiers/${dossierId}/getuigen", DossierGetuigenUpdatePage.class);
        mountPage("/beheer/dossiers/${dossierId}/extras", DossierExtrasUpdatePage.class);
        mountPage("/beheer/dossiers/${dossierId}/mails/${mailId}", DossierMailDetailPage.class);
        mountPage("/beheer/dossiers/${dossierId}/mail-opstellen", DossierMailCreatePage.class);
        mountPage("/beheer/dossiers/${dossierId}/betaalmutaties/nieuw", BetaalmutatieCreatePage.class);
        mountPage("/beheer/dossiers/${dossierId}/baliebetaling/#{betaalmutatie}", BaliebetalingCreatePage.class);
        mountPage("/beheer/betalingen", BetalingAdministrationPage.class);
        mountResource("/beheer/dossiers/json", new DossiersJsonResourceReference());
        mountResource("/beheer/dossiers/${dossierId}/json", new DossierJsonResourceReference());
        mountPage("/beheer/trouwlijst", TrouwlijstAdministrationPage.class);
        mountPage("/beheer/extras", TrouwboekjeAdministrationPage.class);
        mountPage("/beheer/extras/nieuw", TrouwboekjeCreatePage.class);
        mountPage("/beheer/extras/${id}", TrouwboekjeUpdatePage.class);
        mountPage("/beheer/locaties/${locatieId}/niet-beschikbare-dagen/nieuw", NietBeschikbareDagCreatePage.class);
        mountPage("/beheer/locaties/${locatieId}/niet-beschikbare-dagen/${id}", NietBeschikbareDagUpdatePage.class);
        mountPage("/beheer/locaties/${locatieId}/niet-beschikbare-dagen/importeren", NietBeschikbareDagImportPage.class);
    }
}
