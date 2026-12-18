package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButtonAppearance;
import nl.rotterdam.verbonden.core.features.betaling_administration.application.BetalingAdministrationService;
import nl.rotterdam.verbonden.core.features.betaling_administration.domain.BetalingWachtNietOpUitslagException;
import nl.rotterdam.verbonden.core.features.betaling_administration.domain.ListBetalingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BetalingStatus;
import nl.rotterdam.verbonden.core.online_betalen.BetaalUitslag;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.model.StringResourceModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

import java.util.UUID;

/**
 * Een medewerker legt zelf de uitslag vast van een online betaling die op de uitslag wacht, voor als de
 * betaalprovider die niet meldt en ook niet kent. Een eigen pagina, zodat het een bewuste, bevestigde stap is.
 */
public class BetalingUitslagVastleggenPage extends DossierBeheerBasePage {

    static final String BETALINGSKENMERK = "betalingskenmerk";
    static final String UITSLAG = "uitslag";

    @SpringBean
    private BetalingAdministrationService betalingAdministrationService;

    private final String betalingskenmerk;
    private final BetaalUitslag uitslag;

    public BetalingUitslagVastleggenPage(PageParameters params) {
        super(params);
        betalingskenmerk = params.get(BETALINGSKENMERK).toString("");
        uitslag = params.get(UITSLAG).toEnum(BetaalUitslag.class, null);
        ListBetalingDto betaling = dossier.betalingen().stream()
                .filter(b -> betalingskenmerk.equals(b.betalingskenmerk()))
                .findFirst()
                .orElse(null);
        if (uitslag == null || betaling == null) {
            throw new RestartResponseException(DossierDetailPage.class, parametersVoor(dossierId, DossierTab.KOSTEN));
        }
        if (betaling.status() != BetalingStatus.GESTART) {
            terugMetMelding();
        }

        pageBody.add(
                new Label("titel", new ResourceModel("beheer.betaling.vastleggen.titel." + uitslag.name())),
                new BookmarkablePageLink<>("terugLink", DossierDetailPage.class,
                        parametersVoor(dossierId, DossierTab.KOSTEN)),
                new Label("waarvoor", betaling.waarvoor()),
                new Label("bedrag", DossierDetailPage.prijs(betaling.bedrag())),
                new Label("gestartOp", DossierDetailPage.datumTijd(betaling.gestartOp())),
                new Label("betalingskenmerk", betalingskenmerk),
                new Label("gevolg", new ResourceModel(
                        "beheer.betaling.vastleggen.gevolg." + betaling.soort().name() + "." + uitslag.name())),
                new FeedbackPanel("feedback"),
                new VastleggenForm("vastleggenForm")
        );
    }

    /** De link naar deze pagina, voor één betaling en de uitslag die de medewerker wil vastleggen. */
    static PageParameters parametersVoor(UUID dossierId, String betalingskenmerk, BetaalUitslag uitslag) {
        return parametersVoor(dossierId)
                .set(BETALINGSKENMERK, betalingskenmerk)
                .set(UITSLAG, uitslag.name());
    }

    /** Terug naar het dossier, met de melding dat de betaling niet meer op de uitslag wacht. */
    private void terugMetMelding() {
        getSession().warn(new StringResourceModel("beheer.betaling.wacht.niet")
                .setParameters(betalingskenmerk).getString());
        throw new RestartResponseException(DossierDetailPage.class, parametersVoor(dossierId, DossierTab.KOSTEN));
    }

    private class VastleggenForm extends Form<Void> {

        VastleggenForm(String id) {
            super(id);
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();
            RdButton vastleggen = new RdButton("vastleggen",
                    new ResourceModel("beheer.betaling.vastleggen.bevestigen." + uitslag.name()));
            vastleggen.setAppearance(RdButtonAppearance.PRIMARY_ACTION);
            add(
                    vastleggen,
                    new BookmarkablePageLink<>("annuleren", DossierDetailPage.class,
                            parametersVoor(dossierId, DossierTab.KOSTEN))
            );
        }

        @Override
        protected void onSubmit() {
            try {
                betalingAdministrationService.legUitslagVast(dossierId, betalingskenmerk, uitslag);
            } catch (BetalingWachtNietOpUitslagException e) {
                terugMetMelding();
            }
            getSession().success(new StringResourceModel("beheer.betaling.vastgelegd." + uitslag.name())
                    .setParameters(betalingskenmerk).getString());
            naarDetailPagina(DossierTab.KOSTEN);
        }
    }
}
