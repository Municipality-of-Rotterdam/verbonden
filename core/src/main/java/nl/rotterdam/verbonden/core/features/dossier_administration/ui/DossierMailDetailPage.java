package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailPogingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailVerzendingDto;
import nl.rotterdam.verbonden.core.features.dossier_mail.domain.DossierMailStatus;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.Component;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.ajax.AbstractAjaxTimerBehavior;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.markup.head.CssHeaderItem;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.head.JavaScriptHeaderItem;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.util.string.StringValueConversionException;

import java.time.Duration;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierDetailPage.datumTijd;

/**
 * Eén e-mail van een dossier: de gegevens, elke verzendpoging en de inhoud zoals die is verstuurd.
 */
public class DossierMailDetailPage extends DossierBeheerBasePage {

    static final String MAIL_ID = "mailId";

    /** Zolang de e-mail in de wachtrij staat, ververst de pagina de verzending zo vaak. */
    static final Duration VERVERSINTERVAL = Duration.ofSeconds(5);

    /**
     * Daarna (10 minuten) stopt het verversen, anders houdt een open tabblad de sessie eindeloos levend. Herladen
     * toont dan de actuele stand.
     */
    static final int MAX_RONDES = 120;

    /** Gegevens en inhoud: bij elke request opnieuw geladen, met een inzage in het inzagelog. */
    private final IModel<DossierMailDto> mail;

    /** De verzendstatus en -pogingen, die de pagina ververst zonder nieuwe inzage. */
    private final IModel<DossierMailVerzendingDto> verzending;

    public DossierMailDetailPage(PageParameters params) {
        super(params);
        long mailId = mailId(params);
        mail = LoadableDetachableModel.of(() -> laadMail(mailId));
        verzending = LoadableDetachableModel.of(() -> laadVerzending(mailId));

        Label status = new Label("status", verzending.map(v -> v.status().getLabel()));
        Label volgendePoging = new Label("volgendePoging", verzending.map(v -> datumTijd(v.volgendePogingOp())));
        WebMarkupContainer verzendpogingen = new WebMarkupContainer("verzendpogingen");
        verzendpogingen.add(
                new ListView<>("pogingen", verzending.map(v -> v.pogingen())) {
                    @Override
                    protected void populateItem(ListItem<DossierMailPogingDto> item) {
                        DossierMailPogingDto poging = item.getModelObject();
                        item.add(
                                new Label("volgnummer", poging.volgnummer()),
                                new Label("tijdstip", datumTijd(poging.tijdstip())),
                                new Label("pogingStatus", poging.status().getLabel()),
                                new Label("foutmelding", poging.foutmelding() != null ? poging.foutmelding() : "")
                        );
                    }
                },
                new Label("geenPogingen", "Er is nog geen poging gedaan om deze e-mail te verzenden.") {
                    @Override
                    protected void onConfigure() {
                        super.onConfigure();
                        setVisible(verzending.getObject().pogingen().isEmpty());
                    }
                });

        pageBody.add(
                new Label("titel", "E-mail - dossier " + dossierId),
                new BookmarkablePageLink<>("terugLink", DossierDetailPage.class, parametersVoor(dossierId, DossierTab.COMMUNICATIE)),

                new Label("onderwerp", mail.map(m -> m.onderwerp())),
                new Label("afzender", mail.map(m -> m.afzender())),
                new Label("medewerker", mail.map(m -> m.medewerker() != null ? m.medewerker() : "-")),
                new Label("ontvanger", mail.map(m -> m.ontvanger() != null ? m.ontvanger() : "-")),
                new Label("type", mail.map(m -> m.type().getLabel())),
                new Label("aangemaakt", mail.map(m -> datumTijd(m.aangemaaktOp()))),
                status.setOutputMarkupId(true),
                volgendePoging.setOutputMarkupId(true),
                verzendpogingen.setOutputMarkupId(true),

                // sandbox zonder allow-scripts: de inhoud kan geen scripts uitvoeren of de beheerpagina aanpassen.
                // allow-same-origin laat dossier-mail-inhoud.js de hoogte van de inhoud meten.
                new WebMarkupContainer("inhoud").add(AttributeModifier.replace("srcdoc", mail.map(m -> m.inhoud())))
        );
        add(new VerversVerzending(status, volgendePoging, verzendpogingen));
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(CssHeaderItem.forReference(
                new PackageResourceReference(DossierMailDetailPage.class, "DossierMailDetailPage.css")));
        response.render(JavaScriptHeaderItem.forReference(
                new PackageResourceReference(DossierMailDetailPage.class, "dossier-mail-inhoud.js")));
    }

    @Override
    protected void onDetach() {
        mail.detach();
        verzending.detach();
        super.onDetach();
    }

    private boolean isInWacht() {
        return verzending.getObject().status() == DossierMailStatus.IN_WACHT;
    }

    /** Ververst de verzending zolang de e-mail in de wachtrij staat, en stopt zodra hij verstuurd of mislukt is. */
    private class VerversVerzending extends AbstractAjaxTimerBehavior {

        private final Component[] teVerversen;
        private int rondes;

        VerversVerzending(Component... teVerversen) {
            super(VERVERSINTERVAL);
            this.teVerversen = teVerversen;
        }

        @Override
        public void onConfigure(Component component) {
            super.onConfigure(component);
            // Niet via isEnabled: dan weigert Wicket een timer-aanroep die al onderweg was toen de mail verstuurd werd
            if (!moetVerversen()) {
                stop(null);
            }
        }

        @Override
        protected void onTimer(AjaxRequestTarget target) {
            rondes++;
            target.add(teVerversen);
            if (!moetVerversen()) {
                stop(target);
            }
        }

        private boolean moetVerversen() {
            return rondes < MAX_RONDES && isInWacht();
        }
    }

    static PageParameters parametersVoor(UUID dossierId, long mailId) {
        return DossierBeheerBasePage.parametersVoor(dossierId).set(MAIL_ID, mailId);
    }

    private long mailId(PageParameters params) {
        try {
            return params.get(MAIL_ID).toLong();
        } catch (StringValueConversionException e) {
            throw terugNaarDossier();
        }
    }

    private DossierMailDto laadMail(long mailId) {
        try {
            return dossierAdministrationService.findMail(dossierId, mailId);
        } catch (IllegalArgumentException e) {
            throw terugNaarDossier();
        }
    }

    private DossierMailVerzendingDto laadVerzending(long mailId) {
        try {
            return dossierAdministrationService.findMailVerzending(dossierId, mailId);
        } catch (IllegalArgumentException e) {
            throw terugNaarDossier();
        }
    }

    private RestartResponseException terugNaarDossier() {
        return new RestartResponseException(DossierDetailPage.class, parametersVoor(dossierId, DossierTab.COMMUNICATIE));
    }
}
