package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierWorkflowService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ToewijzingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.WorkflowStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.form.CheckBox;
import org.apache.wicket.extensions.markup.html.repeater.data.table.DataTable;
import org.apache.wicket.util.tester.FormTester;
import org.apache.wicket.util.visit.IVisit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.ArrayList;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@WithMockUser(username = "beheerder", roles = Roles.BEHEER)
class DossierWorkflowPaginaTest extends BaseWicketTest {
    @Autowired
    private CompleetDossierTestData testData;
    @Autowired
    private DossierWorkflowService workflowService;
    @Autowired
    private MarriageIntakeService intakeService;

    @Test
    void detail_toewijzenEnStatusWijzigen() {
        UUID id = testData.maakConceptDossier();
        detail(id);
        assertThat(tester.getLastResponseAsString()).contains("Werkstatus", "Nieuw", "Behandelaar");

        toewijzen("nieuw");
        assertThat(workflowService.findWorkflow(id).behandelaar()).isEqualTo("nieuw");
        assertThat(workflowService.findWorkflow(id).status()).isEqualTo(WorkflowStatus.TOEGEWEZEN);
        assertThat(tester.getLastResponseAsString()).contains("nieuw", "In behandeling");

        FormTester form = formTester("workflowForm");
        zelfdeOorsprong();
        form.submit(relatief("workflowForm", statusButton(WorkflowStatus.IN_BEHANDELING)));
        assertThat(workflowService.findWorkflow(id).status()).isEqualTo(WorkflowStatus.IN_BEHANDELING);
    }

    @Test
    void detail_herToewijzenVraagtBevestigingEnWeigertVerouderdeBevestiging() {
        UUID id = testData.maakConceptDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(id, "eerste", null)));
        workflowService.wijzigStatus(id, WorkflowStatus.IN_BEHANDELING);
        detail(id);
        toewijzen("tweede");
        assertThat(tester.getLastResponseAsString()).contains("al toegewezen", "eerste", "tweede");
        assertPaginaSerialiseerbaar();
        assertThat(workflowService.findWorkflow(id).behandelaar()).isEqualTo("eerste");

        workflowService.wijsToe(List.of(new ToewijzingDto(id, "derde", "eerste")));
        FormTester bevestig = formTester("workflowForm");
        zelfdeOorsprong();
        bevestig.submit(relatief("workflowForm", pad("bevestigen")));
        assertThat(workflowService.findWorkflow(id).behandelaar()).isEqualTo("derde");
        assertThat(tester.getLastResponseAsString()).contains("Toewijzen is niet gelukt");
    }

    @Test
    void detail_herToewijzenNaBevestiging() {
        UUID id = testData.maakConceptDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(id, "eerste", null)));
        workflowService.wijzigStatus(id, WorkflowStatus.IN_BEHANDELING);
        detail(id);
        toewijzen("tweede");
        FormTester bevestig = formTester("workflowForm");
        zelfdeOorsprong();
        bevestig.submit(relatief("workflowForm", pad("bevestigen")));
        assertThat(workflowService.findWorkflow(id).behandelaar()).isEqualTo("tweede");
    }

    @Test
    void detail_gewijzigdeInvoerBijBevestigenWordtNietUitgevoerd() {
        UUID id = testData.maakConceptDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(id, "eerste", null)));
        workflowService.wijzigStatus(id, WorkflowStatus.IN_BEHANDELING);
        detail(id);
        toewijzen("tweede");
        FormTester bevestig = formTester("workflowForm");
        bevestig.setValue("toewijzing:behandelaar", "derde");
        zelfdeOorsprong();
        bevestig.submit(relatief("workflowForm", pad("bevestigen")));
        assertThat(workflowService.findWorkflow(id).behandelaar()).isEqualTo("eerste");
        assertThat(tester.getLastResponseAsString()).contains("selectie of behandelaar is gewijzigd");
    }

    @Test
    @WithMockUser(username = "ander", roles = Roles.MEDEWERKER)
    void medewerkerZonderToewijsrechtOfEigenaarschap_zietGeenActies() {
        UUID id = testData.maakConceptDossier();
        detail(id);
        assertThat(tester.getLastResponseAsString()).doesNotContain("Toekennen", "Annuleren");
    }

    @Test
    @WithMockUser(username = "ander", roles = Roles.MEDEWERKER)
    void medewerker_filterAjaxVerversingZonderOnzichtbaarToewijzingspaneel() {
        testData.maakConceptDossier();
        tester.startPage(DossierAdministrationPage.class);
        FormTester zoek = formTester("zoekForm");
        zoek.setValue("zoektermVeld", "999990020");
        zelfdeOorsprong();
        tester.executeAjaxEvent(pad("zoektermVeld"), "change");
        assertThat(tester.getLastResponseAsString()).contains("dossierTable")
                .doesNotContain("bevestiging", "toewijzing:behandelaar");
    }

    @Test
    void overzicht_filterEnBatchToewijzen() {
        UUID eerste = testData.maakConceptDossier();
        UUID tweede = tweedeDossier();
        tester.startPage(DossierAdministrationPage.class);
        assertThat(tester.getLastResponseAsString()).contains("Alle behandelaars", "Werkstatus");

        FormTester form = formTester("actiesForm");
        tester.getLastRenderedPage().visitChildren(CheckBox.class, (CheckBox check, IVisit<Void> visit) -> {
            if (check.getId().equals("selecteer")) {
                form.setValue(relatief("actiesForm", check.getPageRelativePath()), true);
            }
        });
        form.setValue("toewijzing:behandelaar", "beheerder");
        zelfdeOorsprong();
        form.submit("toewijzing:toekennen");
        assertThat(workflowService.findWorkflow(eerste).behandelaar()).isEqualTo("beheerder");
        assertThat(workflowService.findWorkflow(tweede).behandelaar()).isEqualTo("beheerder");
        assertThat(tester.getLastResponseAsString()).contains("beheerder", "Toegewezen");
    }

    @Test
    void overzicht_selectieBlijftBewaardOverPaginas() {
        UUID eerste = testData.maakConceptDossier();
        UUID tweede = tweedeDossier();
        DossierAdministrationPage pagina = tester.startPage(DossierAdministrationPage.class);
        DataTable<?, ?> tabel = (DataTable<?, ?>) tester.getComponentFromLastRenderedPage(pad("dossierTable"));
        tabel.setItemsPerPage(1);
        tester.startPage(pagina);
        kiesEersteZichtbareDossier(true);
        tabel.setCurrentPage(1);
        tester.startPage(pagina);
        kiesEersteZichtbareDossier(true);
        FormTester form = formTester("actiesForm");
        form.setValue("toewijzing:behandelaar", "beheerder");
        form.setValue(relatief("actiesForm", pad("selecteer")), true);
        zelfdeOorsprong();
        form.submit("toewijzing:toekennen");
        assertThat(workflowService.findWorkflow(eerste).behandelaar()).isEqualTo("beheerder");
        assertThat(workflowService.findWorkflow(tweede).behandelaar()).isEqualTo("beheerder");
    }

    @Test
    void overzicht_bevestigingToontVolledigeBatchEnVervaltBijDeselectie() {
        UUID eerste = testData.maakConceptDossier();
        UUID tweede = tweedeDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(eerste, "eerste", null)));
        workflowService.wijzigStatus(eerste, WorkflowStatus.IN_BEHANDELING);
        tester.startPage(DossierAdministrationPage.class);
        FormTester form = formTester("actiesForm");
        tester.getLastRenderedPage().visitChildren(CheckBox.class, (CheckBox check, IVisit<Void> visit) -> {
            if (check.getId().equals("selecteer")) {
                form.setValue(relatief("actiesForm", check.getPageRelativePath()), true);
            }
        });
        form.setValue("toewijzing:behandelaar", "nieuwe");
        zelfdeOorsprong();
        form.submit("toewijzing:toekennen");
        assertThat(tester.getLastResponseAsString()).contains(eerste.toString(), tweede.toString(),
                "eerste", "niet toegewezen", "nieuwe");
        assertPaginaSerialiseerbaar();
        kiesEersteZichtbareDossier(false);
        assertThat(tester.getLastRenderedPage().get(pad("bevestiging")).isVisibleInHierarchy()).isFalse();
        assertThat(workflowService.findWorkflow(eerste).behandelaar()).isEqualTo("eerste");
        assertThat(workflowService.findWorkflow(tweede).behandelaar()).isNull();
    }

    @Test
    void overzicht_filterwijzigingLaatBevestigingVervallen() {
        UUID dossier = testData.maakConceptDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(dossier, "eerste", null)));
        workflowService.wijzigStatus(dossier, WorkflowStatus.IN_BEHANDELING);
        tester.startPage(DossierAdministrationPage.class);
        FormTester form = formTester("actiesForm");
        form.setValue(relatief("actiesForm", pad("selecteer")), true);
        form.setValue("toewijzing:behandelaar", "nieuwe");
        zelfdeOorsprong();
        form.submit("toewijzing:toekennen");
        assertThat(tester.getLastResponseAsString()).contains("Bevestig de volledige toewijzing");
        FormTester zoek = formTester("zoekForm");
        zoek.select("behandelaarFilter", 0);
        zelfdeOorsprong();
        tester.executeAjaxEvent(pad("behandelaarFilter"), "change");
        assertThat(tester.getLastRenderedPage().get(pad("bevestiging")).isVisibleInHierarchy()).isFalse();
        assertThat(workflowService.findWorkflow(dossier).behandelaar()).isEqualTo("eerste");
    }

    @Test
    void overzicht_bevestigenMetGewijzigdeSelectieVoertOudeBatchNietUit() {
        UUID eerste = testData.maakConceptDossier();
        UUID tweede = tweedeDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(eerste, "eerste", null)));
        workflowService.wijzigStatus(eerste, WorkflowStatus.IN_BEHANDELING);
        tester.startPage(DossierAdministrationPage.class);
        List<String> checks = new ArrayList<>();
        tester.getLastRenderedPage().visitChildren(CheckBox.class, (CheckBox check, IVisit<Void> visit) -> {
            if (check.getId().equals("selecteer")) {
                checks.add(relatief("actiesForm", check.getPageRelativePath()));
            }
        });
        assertThat(checks).hasSize(2);
        FormTester form = formTester("actiesForm");
        checks.forEach(path -> form.setValue(path, true));
        form.setValue("toewijzing:behandelaar", "nieuwe");
        zelfdeOorsprong();
        form.submit("toewijzing:toekennen");

        checks.clear();
        tester.getLastRenderedPage().visitChildren(CheckBox.class, (CheckBox check, IVisit<Void> visit) -> {
            if (check.getId().equals("selecteer")) {
                checks.add(relatief("actiesForm", check.getPageRelativePath()));
            }
        });
        assertThat(checks).hasSize(2);
        FormTester bevestig = formTester("actiesForm");
        bevestig.setValue(checks.get(0), false);
        bevestig.setValue(checks.get(1), true);
        zelfdeOorsprong();
        bevestig.submit(relatief("actiesForm", pad("bevestigen")));
        assertThat(workflowService.findWorkflow(eerste).behandelaar()).isEqualTo("eerste");
        assertThat(workflowService.findWorkflow(tweede).behandelaar()).isNull();
    }

    private UUID tweedeDossier() {
        long locatie = intakeService.findAllMarriageTypes().stream().filter(t -> t.soort() == CeremonieSoort.KLEIN)
                .map(IntakeMarriageTypeDto::locatieId).findFirst().orElseThrow();
        return intakeService.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.KLEIN,
                locatie, CompleetDossierTestData.BSN_PARTNER_2));
    }

    private void kiesEersteZichtbareDossier(boolean geselecteerd) {
        String check = pad("selecteer");
        FormTester form = formTester("actiesForm");
        form.setValue(relatief("actiesForm", check), geselecteerd);
        zelfdeOorsprong();
        tester.executeAjaxEvent(check, "change");
        assertThat(tester.getLastResponseAsString()).doesNotContain("name=\"toewijzing:behandelaar\"");
    }

    private void detail(UUID id) {
        tester.startPage(DossierDetailPage.class, DossierBeheerBasePage.parametersVoor(id));
    }

    private void toewijzen(String medewerker) {
        FormTester form = formTester("workflowForm");
        form.setValue("toewijzing:behandelaar", medewerker);
        zelfdeOorsprong();
        form.submit("toewijzing:toekennen");
    }

    private void zelfdeOorsprong() {
        tester.addRequestHeader("sec-fetch-site", "same-origin");
    }

    private String statusButton(WorkflowStatus status) {
        return tester.getLastRenderedPage().visitChildren((Component component, IVisit<String> visit) -> {
            if (component.getId().equals("statusWijzigen")
                    && status.getLabel().equals(component.getDefaultModelObject())) {
                visit.stop(component.getPageRelativePath());
            }
        });
    }

    private String relatief(String formId, String componentPath) {
        return componentPath.substring(pad(formId).length() + 1);
    }
}
