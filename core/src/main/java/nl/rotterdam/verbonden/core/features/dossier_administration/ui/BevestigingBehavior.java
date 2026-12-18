package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import org.apache.wicket.Component;
import org.apache.wicket.behavior.Behavior;
import org.apache.wicket.core.util.string.JavaScriptUtils;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.head.OnDomReadyHeaderItem;
import org.apache.wicket.model.IModel;

/**
 * Vraagt in de browser om bevestiging voordat de knop het formulier verstuurt. Kiest de medewerker
 * Annuleren, dan gaat er niets naar de server.
 *
 * <p>Het script staat in de header en krijgt daar de CSP-nonce mee; een inline {@code onclick} zou de
 * Content-Security-Policy blokkeren.
 */
class BevestigingBehavior extends Behavior {

    private final IModel<String> vraag;

    BevestigingBehavior(IModel<String> vraag) {
        this.vraag = vraag;
    }

    @Override
    public void bind(Component component) {
        component.setOutputMarkupId(true);
    }

    @Override
    public void renderHead(Component component, IHeaderResponse response) {
        response.render(OnDomReadyHeaderItem.forScript(
                "document.getElementById('" + component.getMarkupId() + "').addEventListener('click', "
                        + "function (event) { if (!window.confirm('"
                        + JavaScriptUtils.escapeQuotes(vraag.getObject()) + "')) { event.preventDefault(); } });"));
    }

    @Override
    public void detach(Component component) {
        vraag.detach();
    }
}
