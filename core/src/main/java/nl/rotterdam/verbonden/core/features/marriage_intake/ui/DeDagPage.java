package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlert;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlertType;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.link.Link;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.spring.injection.annot.SpringBean;

import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;

public class DeDagPage extends IntakeBasePage {

    @SpringBean
    private MarriageIntakeService marriageIntakeService;

    private IModel<DossierSamenvattingDto> dossierModel;

    private final Model<String> nietBeschikbaarMelding = Model.of();

    private final RdAlert nietBeschikbaarAlert = new RdAlert("nietBeschikbaarAlert", nietBeschikbaarMelding, RdAlertType.INFO) {
        @Override
        protected void onConfigure() {
            super.onConfigure();
            setVisible(nietBeschikbaarMelding.getObject() != null);
        }
    };

    @Override
    protected IntakeStep getActiveStep() {
        return IntakeStep.DE_DAG;
    }

    @Override
    protected IModel<String> getTitleModel() {
        return new ResourceModel("intake.page.title.dedag");
    }

    @Override
    protected IModel<String> getStepHeadingModel() {
        return new ResourceModel("intake.step.dedag");
    }

    @Override
    protected IModel<String> getStepIntroModel() {
        return dossierModel().map(dossier -> {
            CeremonieSoort soort = dossier.ceremonieSoort();
            return getString(switch (soort) {
                case KLEIN -> "intake.intro.dedag.klein";
                case MIDDELGROOT -> "intake.intro.dedag.middel";
                case GROOT -> "intake.intro.dedag";
            });
        });
    }

    @Override
    protected IModel<DossierSamenvattingDto> getSidebarDossierModel() {
        return dossierModel();
    }

    private IModel<DossierSamenvattingDto> dossierModel() {
        if (dossierModel == null) {
            dossierModel = LoadableDetachableModel.of(() -> marriageIntakeService.findByDossierId(dossierId));
        }
        return dossierModel;
    }

    @Override
    protected boolean toonVolgendeStap() {
        return dossierModel().getObject().ceremonieSoort() == CeremonieSoort.GROOT;
    }

    public static void respond(UUID dossierId) {
        RequestCycle.get().setResponsePage(
                DeDagPage.class,
                makeDossierPageParameters(dossierId)
        );
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();

        IModel<Boolean> isGroot = dossierModel().map(dossier -> dossier.ceremonieSoort() == CeremonieSoort.GROOT);
        WebMarkupContainer kaarten = new WebMarkupContainer("kaarten") {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(isGroot.getObject());
            }
        };
        pageBody.add(kaarten);
        pageBody.add(new DatumKiezenPanel("datumKiezenPanel", dossierId, true) {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(!isGroot.getObject());
            }
        });

        kaarten.add(new Link<Void>("datumLink") {
            @Override
            public void onClick() {
                DatumKiezenPage.respond(dossierId);
            }
        });

        // BABS cannot be chosen yet; the location can be chosen for a large ceremony
        kaarten.add(
                nietBeschikbaarAlert,
                new LocatieLink("locatieLink"),
                new NietBeschikbaarLink("babsLink", "intake.card.babs.niet.beschikbaar")
        );

    }

    /**
     * Bij een grote ceremonie opent de kaart de keuze van de trouwlocatie; bij een andere ceremonie legt de kaart uit
     * waarom dat niet kan.
     */
    private class LocatieLink extends Link<Void> {

        LocatieLink(String id) {
            super(id);
            add(AttributeModifier.replace("class", LoadableDetachableModel.of(() -> isGroot()
                    ? "rd-keuze-card" : "rd-keuze-card rd-keuze-card--niet-beschikbaar")));
        }

        @Override
        public void onClick() {
            if (isGroot()) {
                LocatieKiezenPage.respond(dossierId);
            } else {
                nietBeschikbaarMelding.setObject(getString("intake.card.locatie.niet.beschikbaar.klein"));
            }
        }

        private boolean isGroot() {
            return dossierModel().getObject().ceremonieSoort() == CeremonieSoort.GROOT;
        }
    }

    private class NietBeschikbaarLink extends Link<Void> {

        private final String meldingKey;

        NietBeschikbaarLink(String id, String meldingKey) {
            super(id);
            this.meldingKey = meldingKey;
            add(AttributeModifier.append("class", " rd-keuze-card--niet-beschikbaar"));
        }

        @Override
        public void onClick() {
            CeremonieSoort soort = dossierModel().getObject().ceremonieSoort();
            String key = soort == CeremonieSoort.GROOT ? meldingKey : meldingKey + ".klein";
            nietBeschikbaarMelding.setObject(getString(key));
        }
    }
}
