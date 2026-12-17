package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierMailPogingDto;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.util.string.StringValueConversionException;

import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.dossier_administration.ui.DossierDetailPage.datumTijd;

/**
 * Eén e-mail van een dossier: de gegevens, elke verzendpoging en de inhoud zoals die is verstuurd.
 */
public class DossierMailDetailPage extends DossierBeheerBasePage {

    static final String MAIL_ID = "mailId";

    /** Bij elke request opnieuw geladen, zodat herladen de actuele verzendstatus toont. */
    private final IModel<DossierMailDto> mail;

    public DossierMailDetailPage(PageParameters params) {
        super(params);
        long mailId = mailId(params);
        mail = LoadableDetachableModel.of(() -> laadMail(mailId));

        pageBody.add(
                new Label("titel", "E-mail - dossier " + dossierId),
                new BookmarkablePageLink<>("terugLink", DossierDetailPage.class, parametersVoor(dossierId, DossierTab.COMMUNICATIE)),

                new Label("onderwerp", mail.map(m -> m.onderwerp())),
                new Label("afzender", mail.map(m -> m.afzender())),
                new Label("medewerker", mail.map(m -> m.medewerker() != null ? m.medewerker() : "-")),
                new Label("ontvanger", mail.map(m -> m.ontvanger() != null ? m.ontvanger() : "-")),
                new Label("type", mail.map(m -> m.type().getLabel())),
                new Label("aangemaakt", mail.map(m -> datumTijd(m.aangemaaktOp()))),
                new Label("status", mail.map(m -> m.status().getLabel())),
                new Label("volgendePoging", mail.map(m -> datumTijd(m.volgendePogingOp()))),

                new ListView<>("pogingen", mail.map(m -> m.pogingen())) {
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
                        setVisible(mail.getObject().pogingen().isEmpty());
                    }
                },

                // sandbox zonder rechten: de inhoud kan geen scripts uitvoeren of de beheerpagina aanpassen
                new WebMarkupContainer("inhoud").add(AttributeModifier.replace("srcdoc", mail.map(m -> m.inhoud())))
        );
    }

    @Override
    protected void onDetach() {
        mail.detach();
        super.onDetach();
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

    private RestartResponseException terugNaarDossier() {
        return new RestartResponseException(DossierDetailPage.class, parametersVoor(dossierId, DossierTab.COMMUNICATIE));
    }
}
