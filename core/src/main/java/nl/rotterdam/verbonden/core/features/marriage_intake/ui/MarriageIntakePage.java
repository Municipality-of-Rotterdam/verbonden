package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.ChangeIntakeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlert;
import nl.rotterdam.nl_design_system.wicket.components.alert.RdAlertType;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButton;
import nl.rotterdam.nl_design_system.wicket.components.radio_button.RdRadioButton;
import nl.rotterdam.nl_design_system.wicket.components.radio_group.RdRadioGroup;
import org.apache.wicket.RestartResponseException;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.form.AjaxFormChoiceComponentUpdatingBehavior;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.head.JavaScriptHeaderItem;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.RadioGroup;
import org.apache.wicket.markup.html.link.Link;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.*;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.spring.injection.annot.SpringBean;

import java.time.format.DateTimeFormatter;
import java.util.List;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.extractDossierId;
import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;

public class MarriageIntakePage extends IntakeBasePage {

    private static final DateTimeFormatter DATUM_FORMAT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy");

    @SpringBean
    private MarriageIntakeService marriageIntakeService;

    private RegistratieType registratieType = RegistratieType.GEREGISTREERD_PARTNERSCHAP;

    private CeremonieTaal taal;

    private final RdRadioGroup<CeremonieTaal> taalGroup = new RdRadioGroup<>(
            "taalGroup",
            new PropertyModel<>(this, "taal"),
            new ResourceModel("intake.taal.legend"),
            new ResourceModel("intake.taal.description")
    );

    private final RdRadioGroup<RegistratieType> registrationGroup = new RdRadioGroup<>(
            "registrationGroup",
            new PropertyModel<>(this, "registratieType"),
            new ResourceModel("intake.registratie.legend"),
            new ResourceModel("intake.registratie.description")
    );


    @Override
    protected IntakeStep getActiveStep() {
        return IntakeStep.MIJN_DAG;
    }

    @Override
    protected boolean hasStepNavigation() {
        return false;
    }

    @Override
    protected boolean hasIntakeStepLayout() {
        return true;
    }

    @Override
    protected boolean hasIntakeContentBorder() {
        return false;
    }

    @Override
    protected IModel<String> getStepHeadingModel() {
        return new ResourceModel("intake.step.mijndag");
    }

    @Override
    protected IModel<String> getStepIntroModel() {
        return new ResourceModel("intake.intro.marriageintake");
    }

    @Override
    protected IModel<String> getTitleModel() {
        return new ResourceModel("intake.page.title.marriageintake");
    }

    @Override
    protected boolean requiresDossier() {
        return false;
    }

    @Override
    protected IModel<DossierSamenvattingDto> getSidebarDossierModel() {
        if (dossierId != null) {
            return () -> {
                DossierSamenvattingDto d = marriageIntakeService.findByDossierId(dossierId);
                return new DossierSamenvattingDto(d.id(), registratieType, d.taal(), d.aantalBezoekers(), d.ceremonieSoort(),
                        d.huwelijkstypeTitel(),
                        d.prijs(), d.datumTijdHuwelijk(), d.huwelijksLocatie(), d.locatiePrijs(),
                        d.gegevensBevestigd(), d.getuigenBevestigd(), d.getuigenGedeeltelijkIngevuld(), d.extras(), d.maatwerk(), d.extrasDoorlopen(),
                        d.aantalGekozenAchternamen(), d.partnerGekoppeld(), d.totalPrijs(), d.status(), d.ingediendOp(), d.ontbrekendeOnderdelen());
            };
        }
        return () -> new DossierSamenvattingDto(null, registratieType, taal, null, CeremonieSoort.KLEIN, null, null, null, null, null, false, false, false, List.of(), List.of(), false, 0, false, null,
                DossierStatus.CONCEPT, null, List.of());
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();

        // Zonder dossier in de URL is dit de startpagina, waar de burger ook na het inloggen komt. Heeft de burger al
        // een aanvraag, dan gaat hij verder bij de eerste open stap. Een ingediende aanvraag stuurt IntakeBasePage al
        // door naar de statuspagina. Met het dossier in de URL (via de voortgangslijst of 'Vorige stap')
        // kiest de burger deze pagina bewust en blijft hij hier.
        if (dossierId != null && extractDossierId(getPageParameters()) == null) {
            IntakeStep eersteOpenStap = IntakeStep.eersteOpenStap(marriageIntakeService.findByDossierId(dossierId));
            throw new RestartResponseException(eersteOpenStap.pageClass(), makeDossierPageParameters(dossierId));
        }

        boolean keuzesVervallenBijAndereCeremonie = false;
        if (dossierId != null) {
            DossierSamenvattingDto dossier = marriageIntakeService.findByDossierId(dossierId);
            registratieType = dossier.registratieType();
            taal = dossier.taal();
            keuzesVervallenBijAndereCeremonie = dossier.heeftKeuzesDieBijDeCeremonieHoren();
        }

        Form<Void> form = new Form<>("form");
        pageBody.add(form);

        form.add(new RdAlert("andereCeremonieAlert",
                new ResourceModel("intake.soort.andere.ceremonie.waarschuwing"), RdAlertType.WARNING)
                .setVisible(keuzesVervallenBijAndereCeremonie));


        form.add(registrationGroup);
        RadioGroup<RegistratieType> regRadioGroup = registrationGroup.getRadioGroup();
        registrationGroup.add(new RdRadioButton<>("huwelijk", Model.of(RegistratieType.HUWELIJK), regRadioGroup));
        registrationGroup.add(new RdRadioButton<>("geregistreerdPartnerschap",
                Model.of(RegistratieType.GEREGISTREERD_PARTNERSCHAP), regRadioGroup));
        registrationGroup.add(new Label("registratieMeer", new ResourceModel("intake.registratie.meer.html"))
                .setEscapeModelStrings(false));

        form.add(taalGroup);
        RadioGroup<CeremonieTaal> taalRadioGroup = taalGroup.getRadioGroup();
        taalRadioGroup.setRequired(true);
        taalRadioGroup.setLabel(new ResourceModel("intake.taal.veldnaam"));
        taalGroup.add(new Label("taalToelichting", new ResourceModel("intake.taal.toelichting.html"))
                .setEscapeModelStrings(false),
                new RdRadioButton<>("nederlands", Model.of(CeremonieTaal.NEDERLANDS), taalRadioGroup),
                new RdRadioButton<>("engels", Model.of(CeremonieTaal.ENGELS), taalRadioGroup),
                new RdRadioButton<>("frans", Model.of(CeremonieTaal.FRANS), taalRadioGroup),
                new RdRadioButton<>("duits", Model.of(CeremonieTaal.DUITS), taalRadioGroup),
                new RdRadioButton<>("anders", Model.of(CeremonieTaal.ANDERS), taalRadioGroup));

        // Load ceremony types from database
        List<IntakeMarriageTypeDto> marriageTypes = marriageIntakeService.findAllMarriageTypes();

        form.add(new ListView<>("ceremonyTypesList", marriageTypes) {
            @Override
            protected void populateItem(ListItem<IntakeMarriageTypeDto> item) {
                IntakeMarriageTypeDto dto = item.getModelObject();

                item.add(new Label("titel", dto.titel()));

                // "Vanaf" prefix — only rendered for GROOT
                Label prijsPrefix = new Label("prijsPrefix", dto.prijsPrefix());
                prijsPrefix.setVisible(dto.prijsPrefix() != null);
                item.add(prijsPrefix);

                // Price badge (text only; CSS class utrecht-status-badge applied in HTML)
                item.add(new Label("prijs", "€\u00a0" + dto.prijs().format()));

                // Bullet points
                item.add(new ListView<>("bullets", dto.bulletPoints()) {
                    @Override
                    protected void populateItem(ListItem<String> bulletItem) {
                        bulletItem.add(new Label("bullet", bulletItem.getModel()));
                    }
                });

                // "Eerste mogelijkheid" block — hidden when no date is available
                WebMarkupContainer eersteGelegenheidBox =
                        new WebMarkupContainer("eersteGelegenheidBox");
                boolean heeftDatum = dto.eersteGelegenheid() != null;
                eersteGelegenheidBox.setVisible(heeftDatum);
                eersteGelegenheidBox.add(new Label("eersteGelegenheid",
                        heeftDatum ? dto.eersteGelegenheid().format(DATUM_FORMAT) : ""));
                item.add(eersteGelegenheidBox);

                // Submit button — creates a new dossier or updates an existing one
                item.add(new RdButton("kiesButton", new StringResourceModel("intake.soort.button.prefix").setParameters(dto.titel())) {

                    {
                        setEnabled(dto.active());
                    }
                    @Override
                    public void onSubmit() {
                        if (dossierId != null) {
                            marriageIntakeService.updateIntake(dossierId,
                                    new ChangeIntakeDto(registratieType, dto.id(), dto.locatieId()));
                        } else {
                            dossierId = marriageIntakeService.create(
                                    new CreateDossierDto(registratieType, dto.id(), dto.locatieId(), getCurrentBsn()));
                        }

                        marriageIntakeService.slaTaalOp(dossierId, taal);

                        DeDagPage.respond(dossierId);
                    }
                });
            }
        });

        // "Verder" button — only shown when a dossier already exists
        WebMarkupContainer verderContainer = new WebMarkupContainer("verderContainer");
        verderContainer.setVisible(dossierId != null);
        verderContainer.add(new Link<Void>("verderLink") {
            @Override
            public void onClick() {
                DeDagPage.respond(dossierId);
            }
        });
        pageBody.add(verderContainer);

        registrationGroup.getRadioGroup().add(new AjaxFormChoiceComponentUpdatingBehavior() {
            @Override
            protected void onUpdate(AjaxRequestTarget target) {
                target.add(keuzesSidebar);
            }
        });
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(JavaScriptHeaderItem.forReference(
                new PackageResourceReference(MarriageIntakePage.class, "eenmaal-versturen.js")));
    }

}
