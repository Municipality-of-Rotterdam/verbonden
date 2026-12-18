package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.Authentication;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierWorkflowService;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldSelect;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ToewijzingDto;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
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
        UUID id = ingediendDossier();
        detail(id);
        String html = tester.getLastResponseAsString();
        assertThat(html).contains("Ingediend", "Behandelaar", "Statushistorie", "Annuleren",
                        "rd-dossier-samenvatting__grid")
                .doesNotContain("Werkstatus", "Accepteren", "Afwijzen", "<h2>Behandeling</h2>");
        assertThat(html.indexOf("Statushistorie")).isLessThan(html.indexOf("Toekennen"));

        toewijzen("nieuw");
        assertThat(workflowService.findWorkflow(id).behandelaar()).isEqualTo("nieuw");
        assertThat(workflowService.findWorkflow(id).status()).isEqualTo(DossierStatus.TOEGEWEZEN);
        assertThat(tester.getLastResponseAsString()).contains("nieuw", "Toegewezen",
                "In behandeling nemen", "Toekennen");

        FormTester form = formTester("workflowForm");
        zelfdeOorsprong();
        form.submit(relatief("workflowForm", statusButton(DossierStatus.IN_BEHANDELING)));
        assertThat(workflowService.findWorkflow(id).status()).isEqualTo(DossierStatus.IN_BEHANDELING);
        assertThat(tester.getLastResponseAsString()).contains("In behandeling", "Statushistorie", "nieuw", "Toekennen");
    }

    @Test
    void detail_onvolledigConceptToontWaarschuwingZonderIndienenKnop() {
        UUID id = testData.maakConceptDossier();
        detail(id);

        assertThat(tester.getLastResponseAsString()).contains("kan nog niet worden ingediend");
        tester.assertInvisible(pad("indienen"));
    }

    @Test
    void detail_conceptKanNietWordenToegewezenMaarWelGeannuleerd() {
        UUID id = testData.maakConceptDossier();
        detail(id);
        assertThat(tester.getLastResponseAsString()).contains("Concept", "Annuleren")
                .doesNotContain("Werkstatus", "Toekennen", "Accepteren", "Afwijzen");

        FormTester form = formTester("workflowForm");
        zelfdeOorsprong();
        form.submit(relatief("workflowForm", statusButton(DossierStatus.GEANNULEERD)));
        assertThat(workflowService.findWorkflow(id).status()).isEqualTo(DossierStatus.GEANNULEERD);
        assertThat(tester.getLastResponseAsString()).contains("Geannuleerd", "Statushistorie")
                .doesNotContain("Toekennen");
    }

    @Test
    void detail_annulerenVraagtEerstOmBevestiging() {
        UUID id = ingediendDossier();
        detail(id);

        Component annuleren = tester.getComponentFromLastRenderedPage(statusButton(DossierStatus.GEANNULEERD));
        Component toekennen = tester.getComponentFromLastRenderedPage(pad("toekennen"));
        String html = tester.getLastResponseAsString();
        assertThat(html)
                .contains("document.getElementById('" + annuleren.getMarkupId() + "')",
                        "window.confirm('Weet u zeker dat u dit dossier wilt annuleren?')")
                .doesNotContain("onclick=");
        assertThat(html).doesNotContain("document.getElementById('" + toekennen.getMarkupId() + "')");
        assertThat(workflowService.findWorkflow(id).status()).isEqualTo(DossierStatus.INGEDIEND);
    }

    @Test
    void detail_naAnnulerenWaarschuwingDatDeBurgerGeenBerichtKrijgt() {
        UUID id = ingediendDossier();
        detail(id);

        FormTester form = formTester("workflowForm");
        zelfdeOorsprong();
        form.submit(relatief("workflowForm", statusButton(DossierStatus.GEANNULEERD)));

        assertThat(workflowService.findWorkflow(id).status()).isEqualTo(DossierStatus.GEANNULEERD);
        tester.assertRenderedPage(DossierDetailPage.class);
        assertThat(tester.getLastResponseAsString()).contains("class=\"feedbackPanelWARNING\"",
                "Het dossier is geannuleerd. De burger krijgt hier geen bericht over. Informeer de burger zelf.");
    }

    @Test
    void detail_herToewijzenVraagtBevestigingEnWeigertVerouderdeBevestiging() {
        UUID id = ingediendDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(id, "eerste", null)));
        workflowService.wijzigStatus(id, DossierStatus.IN_BEHANDELING);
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
        UUID id = ingediendDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(id, "eerste", null)));
        workflowService.wijzigStatus(id, DossierStatus.IN_BEHANDELING);
        detail(id);
        toewijzen("tweede");
        FormTester bevestig = formTester("workflowForm");
        zelfdeOorsprong();
        bevestig.submit(relatief("workflowForm", pad("bevestigen")));
        assertThat(workflowService.findWorkflow(id).behandelaar()).isEqualTo("tweede");
    }

    @Test
    void detail_gewijzigdeInvoerBijBevestigenWordtNietUitgevoerd() {
        UUID id = ingediendDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(id, "eerste", null)));
        workflowService.wijzigStatus(id, DossierStatus.IN_BEHANDELING);
        detail(id);
        toewijzen("tweede");
        FormTester bevestig = formTester("workflowForm");
        bevestig.setValue(veld("workflowForm", "behandelaar"), "derde");
        zelfdeOorsprong();
        bevestig.submit(relatief("workflowForm", pad("bevestigen")));
        assertThat(workflowService.findWorkflow(id).behandelaar()).isEqualTo("eerste");
        assertThat(tester.getLastResponseAsString()).contains("selectie of behandelaar is gewijzigd");
    }

    @Test
    @WithMockUser(username = "ander", roles = Roles.MEDEWERKER)
    void medewerkerZonderToewijsrecht_kanEenDossierZonderBehandelaarAnnuleren() {
        UUID id = ingediendDossier();
        detail(id);
        assertThat(tester.getLastResponseAsString()).contains("Annuleren").doesNotContain("Toekennen");

        FormTester form = formTester("workflowForm");
        zelfdeOorsprong();
        form.submit(relatief("workflowForm", statusButton(DossierStatus.GEANNULEERD)));
        assertThat(workflowService.findWorkflow(id).status()).isEqualTo(DossierStatus.GEANNULEERD);
    }

    @Test
    @WithMockUser(username = "ander", roles = Roles.MEDEWERKER)
    void medewerkerZonderToewijsrechtOfEigenaarschap_zietGeenActies() {
        UUID id = ingediendDossier();
        logInAlsBeheerderEn(() -> workflowService.wijsToe(List.of(new ToewijzingDto(id, "collega", null))));
        detail(id);
        assertThat(tester.getLastResponseAsString()).doesNotContain("Toekennen", "Annuleren");
    }

    @Test
    @WithMockUser(username = "ander", roles = Roles.MEDEWERKER)
    void medewerker_filterAjaxVerversingZonderOnzichtbaarToewijzingspaneel() {
        testData.maakConceptDossier();
        tester.startPage(DossierAdministrationPage.class);
        FormTester zoek = formTester("zoekForm");
        zoek.setValue(veld("zoekForm", "zoektermVeld"), "999990020");
        zelfdeOorsprong();
        tester.executeAjaxEvent(tekstveld("zoektermVeld"), "change");
        assertThat(tester.getLastResponseAsString()).contains("dossierTable")
                .doesNotContain("bevestiging", "toewijzing:behandelaar");
    }

    @Test
    void overzicht_filtertOpBehandelaarEnToontStandaardAlleDossiers() {
        UUID toegewezen = ingediendDossier();
        UUID andereBehandelaar = tweedeDossier();
        UUID zonderBehandelaar = testData.maakConceptDossier(new BurgerServiceNummer("999990202"));
        workflowService.wijsToe(List.of(new ToewijzingDto(toegewezen, "beheerder", null)));
        workflowService.wijsToe(List.of(new ToewijzingDto(andereBehandelaar, "collega", null)));

        tester.startPage(DossierAdministrationPage.class);
        assertThat(tester.getLastResponseAsString()).contains(toegewezen.toString(), andereBehandelaar.toString(),
                zonderBehandelaar.toString(), "- alle dossiers -", "- geen behandelaar -",
                "- alle behandelaars -", "beheerder", "collega")
                .containsPattern("<option(?=[^>]*value=\"ALLE_DOSSIERS\")(?=[^>]*selected)[^>]*>");
        assertPaginaSerialiseerbaar();

        kiesBehandelaarFilter(1);
        assertThat(tester.getLastResponseAsString()).contains(zonderBehandelaar.toString())
                .doesNotContain(toegewezen.toString(), andereBehandelaar.toString());

        kiesBehandelaarFilter(2);
        assertThat(tester.getLastResponseAsString()).contains(toegewezen.toString(), andereBehandelaar.toString())
                .doesNotContain(zonderBehandelaar.toString());

        kiesBehandelaarFilter(3);
        assertThat(tester.getLastResponseAsString()).contains(toegewezen.toString())
                .doesNotContain(zonderBehandelaar.toString(), andereBehandelaar.toString());

        kiesBehandelaarFilter(0);
        assertThat(tester.getLastResponseAsString()).contains(toegewezen.toString(), andereBehandelaar.toString(),
                zonderBehandelaar.toString());
    }

    @Test
    void overzicht_filterwijzigingZetPagineringTerug() {
        ingediendDossier();
        tweedeDossier();
        DossierAdministrationPage pagina = tester.startPage(DossierAdministrationPage.class);
        DataTable<?, ?> tabel = (DataTable<?, ?>) tester.getComponentFromLastRenderedPage(pad("dossierTable"));
        tabel.setItemsPerPage(1);
        tabel.setCurrentPage(1);
        tester.startPage(pagina);
        assertThat(tabel.getCurrentPage()).isEqualTo(1);
        kiesBehandelaarFilter(1);
        assertThat(tabel.getCurrentPage()).isZero();
    }

    @Test
    void overzicht_verdwenenBehandelaarInHetFilter_toontWeerAlleDossiers() {
        UUID id = ingediendDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(id, "collega", null)));
        tester.startPage(DossierAdministrationPage.class);
        kiesBehandelaarFilter("SPECIFIEK:collega");
        assertThat(tester.getLastResponseAsString()).contains(id.toString());

        // Iemand anders draagt het laatste dossier van collega over, dus de keuze bestaat niet meer
        workflowService.wijsToe(List.of(new ToewijzingDto(id, "opvolger", "collega")));
        kiesBehandelaarFilter("SPECIFIEK:collega");

        // Ook het filter zelf toont weer alle dossiers, en kent de nieuwe behandelaar
        assertThat(tester.getLastResponseAsString()).contains(id.toString(), "SPECIFIEK:opvolger")
                .doesNotContain("SPECIFIEK:collega")
                .containsPattern("<option(?=[^>]*value=\"ALLE_DOSSIERS\")(?=[^>]*selected)[^>]*>");
    }

    private static void logInAlsBeheerderEn(Runnable actie) {
        Authentication gebruiker = SecurityContextHolder.getContext().getAuthentication();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("beheerder",
                "nvt", List.of(new SimpleGrantedAuthority("ROLE_" + Roles.BEHEER))));
        try {
            actie.run();
        } finally {
            SecurityContextHolder.getContext().setAuthentication(gebruiker);
        }
    }

    private void kiesBehandelaarFilter(String waarde) {
        FormTester form = formTester("zoekForm");
        form.setValue(veld("zoekForm", "behandelaarFilter"), waarde);
        zelfdeOorsprong();
        tester.executeAjaxEvent(((RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(
                pad("behandelaarFilter"))).getInput(), "change");
    }

    private void kiesBehandelaarFilter(int index) {
        FormTester form = formTester("zoekForm");
        form.select(veld("zoekForm", "behandelaarFilter"), index);
        zelfdeOorsprong();
        tester.executeAjaxEvent(((RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(
                pad("behandelaarFilter"))).getInput(), "change");
    }

    @Test
    void overzicht_filterEnBatchToewijzen() {
        UUID eerste = ingediendDossier();
        UUID tweede = tweedeDossier();
        tester.startPage(DossierAdministrationPage.class);
        assertThat(tester.getLastResponseAsString()).contains("- alle dossiers -", "- geen behandelaar -",
                        "- alle behandelaars -", "Status", "utrecht-select")
                .doesNotContain("Werkstatus");

        FormTester form = formTester("actiesForm");
        tester.getLastRenderedPage().visitChildren(CheckBox.class, (CheckBox check, IVisit<Void> visit) -> {
            if (check.getId().equals("selecteer")) {
                form.setValue(relatief("actiesForm", check.getPageRelativePath()), true);
            }
        });
        form.setValue(veld("actiesForm", "behandelaar"), "beheerder");
        zelfdeOorsprong();
        form.submit("toewijzing:toekennen");
        assertThat(workflowService.findWorkflow(eerste).behandelaar()).isEqualTo("beheerder");
        assertThat(workflowService.findWorkflow(tweede).behandelaar()).isEqualTo("beheerder");
        assertThat(tester.getLastResponseAsString()).contains("beheerder", "Toegewezen");
    }

    @Test
    void overzicht_selectieBlijftBewaardOverPaginas() {
        UUID eerste = ingediendDossier();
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
        form.setValue(veld("actiesForm", "behandelaar"), "beheerder");
        form.setValue(relatief("actiesForm", pad("selecteer")), true);
        zelfdeOorsprong();
        form.submit("toewijzing:toekennen");
        assertThat(workflowService.findWorkflow(eerste).behandelaar()).isEqualTo("beheerder");
        assertThat(workflowService.findWorkflow(tweede).behandelaar()).isEqualTo("beheerder");
    }

    @Test
    void overzicht_bevestigingToontVolledigeBatchEnVervaltBijDeselectie() {
        UUID eerste = ingediendDossier();
        UUID tweede = tweedeDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(eerste, "eerste", null)));
        workflowService.wijzigStatus(eerste, DossierStatus.IN_BEHANDELING);
        tester.startPage(DossierAdministrationPage.class);
        FormTester form = formTester("actiesForm");
        tester.getLastRenderedPage().visitChildren(CheckBox.class, (CheckBox check, IVisit<Void> visit) -> {
            if (check.getId().equals("selecteer")) {
                form.setValue(relatief("actiesForm", check.getPageRelativePath()), true);
            }
        });
        form.setValue(veld("actiesForm", "behandelaar"), "nieuwe");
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
        UUID dossier = ingediendDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(dossier, "eerste", null)));
        workflowService.wijzigStatus(dossier, DossierStatus.IN_BEHANDELING);
        tester.startPage(DossierAdministrationPage.class);
        FormTester form = formTester("actiesForm");
        form.setValue(relatief("actiesForm", pad("selecteer")), true);
        form.setValue(veld("actiesForm", "behandelaar"), "nieuwe");
        zelfdeOorsprong();
        form.submit("toewijzing:toekennen");
        assertThat(tester.getLastResponseAsString()).contains("Bevestig de volledige toewijzing");
        FormTester zoek = formTester("zoekForm");
        zoek.select(veld("zoekForm", "behandelaarFilter"), 1);
        zelfdeOorsprong();
        tester.executeAjaxEvent(((RdFormFieldSelect<?>) tester.getComponentFromLastRenderedPage(
                pad("behandelaarFilter"))).getInput(), "change");
        assertThat(tester.getLastRenderedPage().get(pad("bevestiging")).isVisibleInHierarchy()).isFalse();
        assertThat(workflowService.findWorkflow(dossier).behandelaar()).isEqualTo("eerste");
    }

    @Test
    void overzicht_wijzigingMedewerkernummerLaatBevestigingVervallen() {
        UUID dossier = ingediendDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(dossier, "eerste", null)));
        workflowService.wijzigStatus(dossier, DossierStatus.IN_BEHANDELING);
        tester.startPage(DossierAdministrationPage.class);
        FormTester form = formTester("actiesForm");
        form.setValue(relatief("actiesForm", pad("selecteer")), true);
        form.setValue(veld("actiesForm", "behandelaar"), "nieuwe");
        zelfdeOorsprong();
        form.submit("toewijzing:toekennen");
        assertThat(tester.getLastRenderedPage().get(pad("bevestiging")).isVisibleInHierarchy()).isTrue();
        FormTester wijzig = formTester("actiesForm");
        wijzig.setValue(veld("actiesForm", "behandelaar"), "andere");
        zelfdeOorsprong();
        tester.executeAjaxEvent(tekstveld("behandelaar"), "change");
        assertThat(tester.getLastRenderedPage().get(pad("bevestiging")).isVisibleInHierarchy()).isFalse();
        assertThat(workflowService.findWorkflow(dossier).behandelaar()).isEqualTo("eerste");
    }

    @Test
    void overzicht_zoekveldEnMedewerkernummerHebbenGekoppeldLabelZonderInlineStyle() {
        ingediendDossier();
        tester.startPage(DossierAdministrationPage.class);
        String html = tester.getLastResponseAsString();
        for (String veld : List.of("zoektermVeld", "behandelaar")) {
            String inputId = tekstveld(veld).getMarkupId();
            assertThat(html).contains("for=\"" + inputId + "\"").contains("id=\"" + inputId + "\"");
        }
        assertThat(html).contains("Zoeken", "Medewerkernummer").doesNotContain("style=\"");
    }

    @Test
    void overzicht_bevestigenMetGewijzigdeSelectieVoertOudeBatchNietUit() {
        UUID eerste = ingediendDossier();
        UUID tweede = tweedeDossier();
        workflowService.wijsToe(List.of(new ToewijzingDto(eerste, "eerste", null)));
        workflowService.wijzigStatus(eerste, DossierStatus.IN_BEHANDELING);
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
        form.setValue(veld("actiesForm", "behandelaar"), "nieuwe");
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

    private UUID ingediendDossier() {
        UUID id = testData.maakCompleetDossier();
        intakeService.dienIn(id);
        return id;
    }

    private UUID tweedeDossier() {
        UUID id = testData.maakCompleetDossier(new BurgerServiceNummer("999990007"),
                new BurgerServiceNummer("999990019"));
        intakeService.dienIn(id);
        return id;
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
        form.setValue(veld("workflowForm", "behandelaar"), medewerker);
        zelfdeOorsprong();
        form.submit("toewijzing:toekennen");
    }

    private void zelfdeOorsprong() {
        tester.addRequestHeader("sec-fetch-site", "same-origin");
    }

    private String statusButton(DossierStatus status) {
        String label = tester.getLastRenderedPage()
                .getString("dossier.workflow.status.actie." + status.name());
        return tester.getLastRenderedPage().visitChildren((Component component, IVisit<String> visit) -> {
            if (component.getId().equals("statusWijzigen")
                    && label.equals(component.getDefaultModelObjectAsString())) {
                visit.stop(component.getPageRelativePath());
            }
        });
    }

    private Component tekstveld(String id) {
        return ((RdFormFieldTextInput<?>) tester.getComponentFromLastRenderedPage(pad(id))).getTextField();
    }

    private String relatief(String formId, String componentPath) {
        return componentPath.substring(pad(formId).length() + 1);
    }
}
