package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingLooptAlException;
import org.apache.wicket.core.request.handler.PageProvider;
import org.apache.wicket.core.request.handler.RenderPageRequestHandler;
import org.apache.wicket.request.IRequestHandler;
import org.apache.wicket.request.cycle.IRequestCycleListener;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.util.lang.Exceptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Zolang er een betaling loopt, weigert de service elke wijziging van het dossier (zie
 * {@link BetalingLooptAlException}). Dat kan bij elke stap van de aanvraag gebeuren: de burger is na
 * "Bevestig en betaal" teruggegaan zonder te betalen en wijzigt nog iets, vaak met Ajax. In plaats van een
 * foutpagina gaat de burger dan naar de {@link BetalingRetourPage}, met een melding dat de wijziging niet is
 * bewaard. Eén plek voor alle stappen, ook voor een stap die later bijkomt.
 */
public class WijzigenTijdensBetalingListener implements IRequestCycleListener {

    private static final Logger LOG = LoggerFactory.getLogger(WijzigenTijdensBetalingListener.class);

    @Override
    public IRequestHandler onException(RequestCycle cycle, Exception ex) {
        BetalingLooptAlException betalingLoopt = Exceptions.findCause(ex, BetalingLooptAlException.class);
        if (betalingLoopt == null) {
            return null;
        }
        LOG.info("Wijziging geweigerd: {}", betalingLoopt.getMessage());
        return new RenderPageRequestHandler(
                new PageProvider(BetalingRetourPage.naGeweigerdeWijziging(betalingLoopt.getDossierId())),
                RenderPageRequestHandler.RedirectPolicy.ALWAYS_REDIRECT);
    }
}
