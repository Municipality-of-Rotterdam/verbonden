package nl.rotterdam.verbonden.core.features.marriage_intake.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierSamenvattingDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveExtrasDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.TrouwboekjeKeuzeDto;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.form.AjaxFormChoiceComponentUpdatingBehavior;
import org.apache.wicket.ajax.form.AjaxFormComponentUpdatingBehavior;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.AbstractLink;
import org.apache.wicket.markup.html.form.CheckBox;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.Radio;
import org.apache.wicket.markup.html.form.RadioGroup;
import org.apache.wicket.markup.html.form.SubmitLink;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LambdaModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.model.StringResourceModel;
import org.apache.wicket.model.util.ListModel;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.apache.wicket.validation.validator.RangeValidator;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.features.marriage_intake.ui.DossierPageParameterUtil.makeDossierPageParameters;

public class ExtrasPage extends IntakeBasePage {

    @SpringBean
    private MarriageIntakeService marriageIntakeService;

    private ExtrasForm extrasForm;

    @Override
    protected IntakeStep getActiveStep() {
        return IntakeStep.EXTRAS;
    }

    @Override
    protected IModel<String> getTitleModel() {
        return new ResourceModel("intake.page.title.extras");
    }

    @Override
    protected IModel<String> getStepHeadingModel() {
        return new ResourceModel("extras.heading");
    }

    @Override
    protected IModel<String> getStepIntroModel() {
        return new ResourceModel("extras.intro");
    }

    @Override
    protected IModel<DossierSamenvattingDto> getSidebarDossierModel() {
        return LoadableDetachableModel.of(() -> marriageIntakeService.findByDossierId(dossierId));
    }

    public static void respond(UUID dossierId) {
        RequestCycle.get().setResponsePage(
                ExtrasPage.class,
                makeDossierPageParameters(dossierId)
        );
    }

    @Override
    protected boolean hasIntakeContentBorder() {
        return false;
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();

        DossierSamenvattingDto dossier = marriageIntakeService.findByDossierId(dossierId);
        SaveExtrasDto selecties = marriageIntakeService.findExtrasSelecties(dossierId);
        boolean isGroot = dossier.ceremonieSoort() == CeremonieSoort.GROOT;
        boolean isHuwelijk = dossier.registratieType() == RegistratieType.HUWELIJK;

        extrasForm = new ExtrasForm("extrasForm", selecties, dossier, isGroot, isHuwelijk);
        pageBody.add(extrasForm);
    }

    /**
     * 'Volgende stap' staat buiten het formulier, maar verstuurt het wel. Zo kan de burger pas verder
     * als het verplichte aantal bezoekers geldig is ingevuld.
     */
    @Override
    protected AbstractLink newVolgendeStapLink(String id, IntakeStep targetStep) {
        return new SubmitLink(id) {
            @Override
            public Form<?> getForm() {
                return extrasForm;
            }

            @Override
            public void onAfterSubmit() {
                marriageIntakeService.markeerExtrasDoorlopen(dossierId);
                gaNaarStap(targetStep);
            }
        };
    }

    private class ExtrasForm extends Form<ExtrasFormDto> {

        private final boolean isGroot;
        private final boolean isHuwelijk;
        private WebMarkupContainer trouwboekjeSection;

        private final CeremonieSoort ceremonieSoort;
        private final CeremonieTaal taal;

        ExtrasForm(String id, SaveExtrasDto selecties, DossierSamenvattingDto dossier, boolean isGroot, boolean isHuwelijk) {
            super(id, Model.of(ExtrasFormDto.vanSelecties(selecties, dossier.aantalBezoekers())));
            this.ceremonieSoort = dossier.ceremonieSoort();
            this.taal = dossier.taal();
            this.isGroot = isGroot;
            this.isHuwelijk = isHuwelijk;
        }

        @Override
        protected void onInitialize() {
            super.onInitialize();

            IModel<ExtrasFormDto> model = getModel();

            // --- Aantal bezoekers ---
            RdFormFieldTextInput<Integer> aantalBezoekersVeld = new RdFormFieldTextInput<>("aantalBezoekersInput",
                    LambdaModel.of(model, ExtrasFormDto::getAantalBezoekers, ExtrasFormDto::setAantalBezoekers),
                    new ResourceModel("extras.bezoekers.label"));
            // Een tekstveld met numeriek toetsenbord, zodat de browser geen stepper toont
            aantalBezoekersVeld.setHtmlInputType("text").setModelType(Integer.class);
            aantalBezoekersVeld.setVisible(ceremonieSoort != CeremonieSoort.KLEIN);
            aantalBezoekersVeld.setOutputMarkupId(true);
            aantalBezoekersVeld.withTextInput((rdTextInput, _) -> {
                rdTextInput.setRequired(true);
                rdTextInput.add(AttributeModifier.replace("inputmode", "numeric"));
                rdTextInput.add(RangeValidator.range(ceremonieSoort.getMinAantalBezoekers(), ceremonieSoort.getMaxAantalBezoekers()));
                rdTextInput.add(new AjaxFormComponentUpdatingBehavior("change") {
                    @Override
                    protected void onUpdate(AjaxRequestTarget target) {
                        marriageIntakeService.slaAantalBezoekersOp(dossierId, getModelObject().getAantalBezoekers());
                        target.add(aantalBezoekersVeld, keuzesSidebar);
                    }

                    @Override
                    protected void onError(AjaxRequestTarget target, RuntimeException e) {
                        // Een fout uit onUpdate (zoals een lopende betaling) niet inslikken
                        super.onError(target, e);
                        target.add(aantalBezoekersVeld);
                    }
                });
            });
            WebMarkupContainer bezoekersSection = new WebMarkupContainer("bezoekersSection");
            bezoekersSection.add(
                    new Label("bezoekersMaximum", ceremonieSoort == CeremonieSoort.KLEIN
                            ? new ResourceModel(taal == CeremonieTaal.ANDERS
                                    ? "extras.bezoekers.klein.tolk" : "extras.bezoekers.klein")
                            : new StringResourceModel("extras.bezoekers.maximum").setParameters(ceremonieSoort.getMinAantalBezoekers(), ceremonieSoort.getMaxAantalBezoekers())), aantalBezoekersVeld);
            add(bezoekersSection);

            // --- Ringen uitwisselen ---
            WebMarkupContainer ringenSection = new WebMarkupContainer("ringenSection");
            RadioGroup<Boolean> ringenUitwisselenGroup = new RadioGroup<>("ringenUitwisselenGroup",
                    LambdaModel.of(model, ExtrasFormDto::isRingenUitwisselen, ExtrasFormDto::setRingenUitwisselen));
            ringenUitwisselenGroup.add(new Radio<>("ringenUitwisselenJa", Model.of(true), ringenUitwisselenGroup),
                    new Radio<>("ringenUitwisselenNee", Model.of(false), ringenUitwisselenGroup));
            ringenUitwisselenGroup.add(new AjaxFormChoiceComponentUpdatingBehavior() {
                @Override
                protected void onUpdate(AjaxRequestTarget target) {
                    slaOp();
                    target.add(keuzesSidebar);
                }
            });
            ringenSection.add(ringenUitwisselenGroup);

            // --- Muziek ---
            WebMarkupContainer muziekSection = new WebMarkupContainer("muziekSection") {
                @Override
                protected void onConfigure() {
                    super.onConfigure();
                    setVisible(isGroot);
                }
            };
            CheckBox muziekCheckbox = new CheckBox("muziekCheckbox",
                    LambdaModel.of(model, ExtrasFormDto::isMuziek, ExtrasFormDto::setMuziek));
            muziekCheckbox.add(new AjaxFormComponentUpdatingBehavior("change") {
                @Override
                protected void onUpdate(AjaxRequestTarget target) {
                    slaOp();
                    target.add(keuzesSidebar);
                }
            });
            muziekSection.add(muziekCheckbox);
            WebMarkupContainer ceremonieExtrasSection = new WebMarkupContainer("ceremonieExtrasSection");
            ceremonieExtrasSection.add(ringenSection, muziekSection);
            add(ceremonieExtrasSection);

            // --- Trouwboekje ---
            List<TrouwboekjeKeuzeDto> trouwboekjes = marriageIntakeService.findActieveTrouwboekjes();
            trouwboekjeSection = new WebMarkupContainer("trouwboekjeSection");
            trouwboekjeSection.setOutputMarkupId(true);
            trouwboekjeSection.add(bouwTrouwboekjeKeuzeList("trouwboekjeKeuzes", trouwboekjes,
                    LambdaModel.of(model, ExtrasFormDto::getTrouwboekjeId, ExtrasFormDto::setTrouwboekjeId)));
            add(trouwboekjeSection);

            // --- Internationale akte ---
            WebMarkupContainer internationaleAkteSection = new WebMarkupContainer("internationaleAkteSection") {
                @Override
                protected void onConfigure() {
                    super.onConfigure();
                    setVisible(isHuwelijk);
                }
            };
            CheckBox internationaleAkteCheckbox = new CheckBox("internationaleAkteCheckbox",
                    LambdaModel.of(model, ExtrasFormDto::isInternationaleAkte, ExtrasFormDto::setInternationaleAkte));
            internationaleAkteCheckbox.add(new AjaxFormComponentUpdatingBehavior("change") {
                @Override
                protected void onUpdate(AjaxRequestTarget target) {
                    slaOp();
                    target.add(keuzesSidebar);
                }
            });
            internationaleAkteSection.add(internationaleAkteCheckbox, new Label("internationaleAktePrijs",
                    marriageIntakeService.findInternationaleAktePrijs(dossierId).format()));
            add(internationaleAkteSection);
        }

        private ListView<TrouwboekjeKeuzeDto> bouwTrouwboekjeKeuzeList(String id, List<TrouwboekjeKeuzeDto> trouwboekjes,
                                                                       IModel<Long> geselecteerdIdModel) {
            return new ListView<>(id, new ListModel<>(trouwboekjes)) {
                @Override
                protected void populateItem(ListItem<TrouwboekjeKeuzeDto> item) {
                    TrouwboekjeKeuzeDto trouwboekje = item.getModelObject();

                    WebMarkupContainer keuzeItem = new WebMarkupContainer("keuzeItem");
                    boolean isGeselecteerd = Objects.equals(trouwboekje.id(), geselecteerdIdModel.getObject());

                    if (trouwboekje.afbeelding() != null && !trouwboekje.afbeelding().isBlank()) {
                        keuzeItem.add(new WebMarkupContainer("afbeelding")
                                .add(AttributeModifier.replace("src", opgeslagenUrl(trouwboekje.afbeelding()))));
                    } else {
                        keuzeItem.add(new WebMarkupContainer("afbeelding").setVisible(false));
                    }

                    keuzeItem.add(new Label("naam", Model.of(trouwboekje.naam())));

                    WebMarkupContainer prijsContainer = new WebMarkupContainer("prijsContainer");
                    prijsContainer.setVisible(trouwboekje.prijs() != null);
                    if (trouwboekje.prijs() != null) {
                        prijsContainer.add(new Label("prijs", Model.of(trouwboekje.prijs().format())));
                    } else {
                        prijsContainer.add(new Label("prijs", Model.of("")));
                    }
                    keuzeItem.add(prijsContainer);

                    if (trouwboekje.omschrijving() != null) {
                        keuzeItem.add(new Label("omschrijving", Model.of(trouwboekje.omschrijving())));
                    } else {
                        keuzeItem.add(new Label("omschrijving", Model.of("")).setVisible(false));
                    }

                    CheckBox selectCheckbox = new CheckBox("selectCheckbox", Model.of(isGeselecteerd));
                    // Vaste markup-id, zodat Wicket de focus na het verversen van de keuzes terugzet
                    selectCheckbox.setMarkupId("trouwboekje-" + trouwboekje.id());
                    selectCheckbox.add(new AjaxFormComponentUpdatingBehavior("change") {
                        @Override
                        protected void onUpdate(AjaxRequestTarget target) {
                            Boolean checked = ((CheckBox) getComponent()).getModelObject();
                            if (Boolean.TRUE.equals(checked)) {
                                geselecteerdIdModel.setObject(trouwboekje.id());
                            } else {
                                geselecteerdIdModel.setObject(null);
                            }
                            slaOp();
                            // Andere kaarten opnieuw renderen zodat er maximaal één trouwboekje gekozen is
                            target.add(trouwboekjeSection, keuzesSidebar);
                        }
                    });
                    keuzeItem.add(selectCheckbox);
                    item.add(keuzeItem);
                }
            };
        }


        @Override
        protected void onSubmit() {
            slaOp();
            if (ceremonieSoort != CeremonieSoort.KLEIN) {
                marriageIntakeService.slaAantalBezoekersOp(dossierId, getModelObject().getAantalBezoekers());
            }
            setResponsePage(ExtrasPage.class, makeDossierPageParameters(dossierId));
        }

        private void slaOp() {
            ExtrasFormDto f = getModelObject();
            marriageIntakeService.slaExtrasOp(dossierId, new SaveExtrasDto(
                    f.isRingenUitwisselen(),
                    f.isMuziek(),
                    f.getTrouwboekjeId(),
                    f.isInternationaleAkte()
            ));
        }
    }
}
