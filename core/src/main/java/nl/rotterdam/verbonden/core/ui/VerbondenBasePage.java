package nl.rotterdam.verbonden.core.ui;

import de.agilecoders.wicket.webjars.request.resource.WebjarsCssResourceReference;
import nl.rotterdam.nl_design_system.rotterdam_css.wicket.NldsRotterdamDesignSystemThemeBehavior;
import nl.rotterdam.nl_design_system.wicket.components.body.RdBodyTransparentContainer;
import nl.rotterdam.nl_design_system.wicket.components.root.RdRootTransparentContainer;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.markup.head.CssHeaderItem;
import org.apache.wicket.markup.head.HeaderItem;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.head.MetaDataHeaderItem;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.protocol.http.servlet.ServletWebRequest;

/**
 * Gemeenschappelijke basis voor de beheer- en burgerpagina's: het thema, de {@code root}-, {@code body}- en
 * {@code favicon}-elementen en de header-items die elke pagina nodig heeft. Heeft bewust geen eigen markup; elke
 * subklasse levert haar eigen volledige HTML met deze wicket:id's.
 */
public abstract class VerbondenBasePage extends WebPage {

    private static final HeaderItem BOOTSTRAP_GRID_HEADER_ITEM =
            CssHeaderItem.forReference(new WebjarsCssResourceReference("bootstrap/current/css/bootstrap-grid.min.css"));
    private static final HeaderItem BOOTSTRAP_UTILITIES_HEADER_ITEM =
            CssHeaderItem.forReference(new WebjarsCssResourceReference("bootstrap/current/css/bootstrap-utilities.min.css"));

    protected VerbondenBasePage() {
        // Het thema van de gemeente: zet de CSS-class en de thema-CSS op <html>. Zodra een tweede gemeente
        // aansluit, komt de keuze voor het thema uit de configuratie.
        add(new RdRootTransparentContainer("root")
                .add(NldsRotterdamDesignSystemThemeBehavior.INSTANCE));
        add(new RdBodyTransparentContainer("body"));
        add(new WebMarkupContainer("favicon")
                .add(AttributeModifier.replace("href", imageUrl("favicon.svg"))));
    }

    /** De URL van een afbeelding in {@code /images}, rekening houdend met het context path van de applicatie. */
    protected String imageUrl(String bestandsnaam) {
        return contextUrl("/images/" + bestandsnaam);
    }

    /**
     * Het absolute pad binnen de applicatie, voorafgegaan door het context path (bijv. {@code /verbonden}).
     * {@code contextUrl("/")} is de context root.
     */
    protected String contextUrl(String pad) {
        return contextPath() + pad;
    }

    /**
     * Een URL uit de database, zoals de foto van een trouwlocatie. Een pad dat met {@code /} begint, wijst naar
     * een bestand van de applicatie en krijgt het context path ervoor. Een volledige URL, of een pad waar het
     * context path al in staat, blijft zoals het is.
     */
    protected String opgeslagenUrl(String url) {
        if (url == null || !url.startsWith("/") || url.startsWith("//")) {
            return url;
        }
        String contextPath = contextPath();
        if (contextPath.isEmpty() || url.startsWith(contextPath + "/")) {
            return url;
        }
        return contextPath + url;
    }

    private String contextPath() {
        return ((ServletWebRequest) getRequest())
                .getContainerRequest()
                .getContextPath();
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(BOOTSTRAP_GRID_HEADER_ITEM);
        response.render(BOOTSTRAP_UTILITIES_HEADER_ITEM);
        // De Stencil-iconen (rods-icon-*) voegen zelf <style>-blokken toe; via deze meta-tag geven ze
        // die de CSP-nonce mee, anders blokkeert de style-src-directive ze.
        response.render(MetaDataHeaderItem.forMetaTag("csp-nonce",
                WebApplication.get().getCspSettings().getNonce(getRequestCycle())));
    }
}
