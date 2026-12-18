package nl.rotterdam.verbonden.core.burger_common;

import nl.rotterdam.verbonden.core.WicketApplication;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import nl.rotterdam.verbonden.core.identity.PersonInfo;
import nl.rotterdam.verbonden.core.identity.PersonLookupService;
import nl.rotterdam.verbonden.core.ui.VerbondenBasePage;
import nl.rotterdam.nl_design_system.rotterdam_extensions.wicket.components.rotterdam_icon.RotterdamIconBehavior;
import nl.rotterdam.nl_design_system.rotterdam_extensions.wicket.components.rotterdam_icon.RotterdamIconType;
import nl.rotterdam.nl_design_system.rotterdam_extensions.wicket.components.rotterdam_logo.RotterdamLogoImage;
import nl.rotterdam.nl_design_system.wicket.components.logo.RdLogoBorder;
import nl.rotterdam.nl_design_system.wicket.components.page_body.RdPageBodyBorder;
import nl.rotterdam.nl_design_system.wicket.components.page_footer.RdPageFooterBorder;
import nl.rotterdam.nl_design_system.wicket.components.page_header.RdPageHeaderBorder;
import nl.rotterdam.nl_design_system.wicket.components.page_layout.RdPageLayoutBorder;
import org.apache.wicket.markup.head.CssHeaderItem;
import org.apache.wicket.markup.head.HeaderItem;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.link.ExternalLink;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;

public abstract class BurgerBasePage extends VerbondenBasePage {

    private static final Logger log = LoggerFactory.getLogger(BurgerBasePage.class);

    private static final String OFFICIELE_NAAM_SESSION_KEY = BurgerBasePage.class.getName() + ".officieleNaam";

    private static final HeaderItem BURGER_BASE_PAGE_HEADER_ITEM = CssHeaderItem.forReference(new PackageResourceReference(BurgerBasePage.class, "BurgerBasePage.css"));

    protected final RdPageBodyBorder pageBody;

    @SpringBean
    private CurrentUserProvider currentUserProvider;

    @SpringBean
    private PersonLookupService personLookupService;

    protected abstract IModel<String> getTitleModel();

    public BurgerBasePage() {
        add(new Label("pageTitle", getTitleModel()));

        RdPageLayoutBorder pageLayout = new RdPageLayoutBorder("pageLayout");
        add(pageLayout);

        RdPageHeaderBorder pageHeader = new RdPageHeaderBorder("pageHeader");
        pageLayout.add(pageHeader);

        RdLogoBorder logo = new RdLogoBorder("logo");
        // Het logo gaat altijd naar de context root van de applicatie (bijv. /verbonden/), niet naar / van de host.
        ExternalLink homeLink = new ExternalLink("homeLink", contextUrl("/"));
        homeLink.add(new RotterdamLogoImage("rotterdamLogoImage"));
        logo.add(homeLink);
        pageHeader.add(logo);

        WebMarkupContainer userBar = new WebMarkupContainer("userBar") {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(isBurger());
            }
        };
        userBar.add(new WebMarkupContainer("userIcon")
                .add(new RotterdamIconBehavior(RotterdamIconType.USER)));
        userBar.add(new Label("userName", LoadableDetachableModel.of(this::currentUserOfficieleNaam)));
        userBar.add(new ExternalLink("logOutLink", WicketApplication.get().getBurgerLogoutUrl())
                .add(new WebMarkupContainer("logOutIcon")
                        .add(new RotterdamIconBehavior(RotterdamIconType.LOG_OUT))));
        pageHeader.add(userBar);

        pageBody = new RdPageBodyBorder("pageBody");
        pageLayout.add(pageBody);

        RdPageFooterBorder pageFooter = new RdPageFooterBorder("pageFooter");
        pageFooter.add(new RotterdamLogoImage("footerLogoImage"));
        pageLayout.add(pageFooter);
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(BURGER_BASE_PAGE_HEADER_ITEM);
    }

    /**
     * De officiële naam (voorletters + achternaam) wordt één keer per sessie opgezocht (niet
     * bij elke paginaweergave een BRP-bevraging) en gekoppeld aan het BSN, zodat een andere
     * burger in dezelfde sessie nooit de naam van de vorige ziet. Faalt het opzoeken, dan blijft de naam leeg, zodat
     * pagina's (en de foutpagina) blijven werken. Een ongeldig BSN blijft wel een harde fout.
     */
    private String currentUserOfficieleNaam() {
        if (!isBurger()) {
            return "";
        }
        BurgerServiceNummer bsn = getCurrentBsn();
        if (getSession().getAttribute(OFFICIELE_NAAM_SESSION_KEY) instanceof SessionOfficieleNaam(
                String cachedBsn, String cachedOfficieleNaam
        )
                && cachedBsn.equals(bsn.getValue())) {
            return cachedOfficieleNaam;
        }
        try {
            String officieleNaam = personLookupService.findByBsn(bsn)
                    .map(PersonInfo::officieleNaam)
                    .orElse("");
            getSession().setAttribute(OFFICIELE_NAAM_SESSION_KEY, new SessionOfficieleNaam(bsn.getValue(), officieleNaam));
            return officieleNaam;
        } catch (RuntimeException e) {
            log.warn("Naam voor de header kon niet worden opgehaald", e);
            return "";
        }
    }

    private record SessionOfficieleNaam(String bsn, String officieleNaam) implements Serializable {
    }

    /**
     * Alleen een burger heeft een BSN. Ook een medewerker of een anoniem gemaakte bezoeker kan een
     * (fout)pagina met deze header zien; voor hen blijft de gebruikersbalk weg.
     */
    private boolean isBurger() {
        return currentUserProvider.getCurrentUser().hasRole("BURGER");
    }

    protected BurgerServiceNummer getCurrentBsn() {
        return new BurgerServiceNummer(currentUserProvider.getCurrentUser().getUserId());
    }
}
