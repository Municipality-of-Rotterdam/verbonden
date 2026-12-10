package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierWorkflowService;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ToewijzingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.WorkflowDto;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.form.AjaxFormComponentUpdatingBehavior;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Button;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.spring.injection.annot.SpringBean;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

abstract class WorkflowToewijzingPanel extends Panel {
    @SpringBean
    private DossierWorkflowService workflowService;
    @SpringBean
    private CurrentUserProvider currentUserProvider;

    private final IModel<List<UUID>> dossiers;
    private final IModel<Boolean> beschikbaar;
    private final Model<String> behandelaar = Model.of();
    private List<ToewijzingDto> teBevestigen = new ArrayList<>();
    private WebMarkupContainer bevestiging;

    WorkflowToewijzingPanel(String id, IModel<List<UUID>> dossiers, IModel<Boolean> beschikbaar) {
        super(id);
        this.dossiers = dossiers;
        this.beschikbaar = beschikbaar;
        setOutputMarkupPlaceholderTag(true);
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        bevestiging = new WebMarkupContainer("bevestiging") {
            @Override
            protected void onConfigure() {
                super.onConfigure();
                setVisible(!teBevestigen.isEmpty());
            }
        };
        bevestiging.setOutputMarkupPlaceholderTag(true);
        bevestiging.add(
                new Label("melding", (IModel<String>) () -> "Bevestig de volledige toewijzing aan "
                        + teBevestigen.getFirst().behandelaar() + ": "
                        + teBevestigen.stream()
                        .map(dto -> dto.dossierId() + " (huidige behandelaar: "
                                + (dto.bevestigdeHuidigeBehandelaar() != null
                                ? dto.bevestigdeHuidigeBehandelaar() : "niet toegewezen") + ")")
                        .collect(Collectors.joining(", ")) + ". Eén of meer dossiers zijn al toegewezen."),
                new Button("bevestigen") {
                    @Override
                    public void onSubmit() {
                        if (!komtOvereenMetBevestiging()) {
                            vergeetBevestiging();
                            error("De selectie of behandelaar is gewijzigd. Controleer en bevestig de toewijzing opnieuw.");
                            return;
                        }
                        uitvoeren(teBevestigen);
                    }
                },
                new Button("annuleren") {
                    @Override
                    public void onSubmit() {
                        teBevestigen.clear();
                    }
                }.setDefaultFormProcessing(false));
        RdFormFieldTextInput<String> invoer = new RdFormFieldTextInput<>("behandelaar", behandelaar,
                Model.of("Medewerkernummer"), Model.of(""));
        invoer.withTextInput((textField, formField) -> textField.add(new AjaxFormComponentUpdatingBehavior("change") {
            @Override
            protected void onUpdate(AjaxRequestTarget target) {
                vergeetBevestiging();
                target.add(bevestiging);
            }
        }));
        add(invoer,
                new Button("toekennen") {
                    @Override
                    public void onSubmit() {
                        voorbereiden();
                    }
                }, bevestiging);
    }

    void vergeetBevestiging() {
        teBevestigen = new ArrayList<>();
    }

    WebMarkupContainer bevestiging() {
        return bevestiging;
    }

    private boolean komtOvereenMetBevestiging() {
        List<UUID> selectie = dossiers.getObject();
        String nieuweBehandelaar = behandelaar.getObject();
        return !teBevestigen.isEmpty() && selectie != null && nieuweBehandelaar != null
                && nieuweBehandelaar.trim().equals(teBevestigen.getFirst().behandelaar())
                && new HashSet<>(selectie).equals(teBevestigen.stream()
                        .map(ToewijzingDto::dossierId).collect(Collectors.toSet()));
    }

    @Override
    protected void onConfigure() {
        super.onConfigure();
        setVisible(WorkflowActies.magToewijzen(currentUserProvider.getCurrentUser())
                && Boolean.TRUE.equals(beschikbaar.getObject()));
    }

    private void voorbereiden() {
        teBevestigen.clear();
        String nieuweBehandelaar = behandelaar.getObject();
        List<UUID> geselecteerd = dossiers.getObject();
        if (nieuweBehandelaar == null || nieuweBehandelaar.isBlank()) {
            error("Vul een medewerkernummer in.");
            return;
        }
        if (geselecteerd == null || geselecteerd.isEmpty()) {
            error("Selecteer ten minste één dossier.");
            return;
        }
        try {
            List<ToewijzingDto> opdrachten = new ArrayList<>();
            for (UUID id : geselecteerd.stream().distinct().toList()) {
                WorkflowDto workflow = workflowService.findWorkflow(id);
                opdrachten.add(new ToewijzingDto(id, nieuweBehandelaar.trim(), workflow.behandelaar()));
            }
            if (opdrachten.stream().anyMatch(dto -> dto.bevestigdeHuidigeBehandelaar() != null)) {
                teBevestigen = opdrachten;
            } else {
                uitvoeren(opdrachten);
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            error(e.getMessage());
        } catch (AccessDeniedException e) {
            error("U heeft geen rechten voor deze actie.");
        } catch (OptimisticLockingFailureException e) {
            error("Het dossier is intussen door iemand anders gewijzigd. Ververs de pagina en probeer het opnieuw.");
        }
    }

    private void uitvoeren(List<ToewijzingDto> opdrachten) {
        if (opdrachten.isEmpty()) {
            error("Selecteer opnieuw de dossiers die u wilt toewijzen.");
            return;
        }
        try {
            workflowService.wijsToe(opdrachten);
            teBevestigen = new ArrayList<>();
            naToewijzen();
        } catch (IllegalArgumentException | IllegalStateException e) {
            teBevestigen = new ArrayList<>();
            error("Toewijzen is niet gelukt. Controleer de actuele gegevens en probeer opnieuw: " + e.getMessage());
        } catch (AccessDeniedException e) {
            teBevestigen = new ArrayList<>();
            error("U heeft geen rechten voor deze actie.");
        } catch (OptimisticLockingFailureException e) {
            teBevestigen = new ArrayList<>();
            error("Het dossier is intussen door iemand anders gewijzigd. Ververs de pagina en probeer het opnieuw.");
        }
    }

    protected abstract void naToewijzen();
}
