package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import jakarta.persistence.EntityManager;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ToewijzingDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.WorkflowHistorieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "beheerder", roles = Roles.BEHEER)
class DossierBeoordelingIntegrationTest {
    @Autowired private DossierAdministrationService administratie;
    @Autowired private DossierWorkflowService workflow;
    @Autowired private MarriageIntakeService intake;
    @Autowired private CompleetDossierTestData testData;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;

    @Test
    void conceptNaarIngediendNaarToegewezenIsOveralDezelfdeStatus() {
        UUID id = testData.maakCompleetDossier();
        assertThat(intake.findStatus(id)).isEqualTo(DossierStatus.CONCEPT);
        assertThat(workflow.findWorkflow(id).status()).isEqualTo(DossierStatus.CONCEPT);
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> workflow.wijzigStatus(id, DossierStatus.INGEDIEND))
                .isInstanceOf(IllegalStateException.class);
        intake.dienIn(id);
        assertThat(intake.findStatus(id)).isEqualTo(DossierStatus.INGEDIEND);
        assertThat(administratie.search(id.toString(), null, PageRequest.of(0, 10))).singleElement().satisfies(dto -> {
            assertThat(dto.status()).isEqualTo(DossierStatus.INGEDIEND);
            assertThat(dto.ingediendOp()).isNotNull();
        });
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        assertThat(intake.findStatus(id)).isEqualTo(DossierStatus.TOEGEWEZEN);
        assertThat(workflow.findWorkflow(id).historie()).extracting(WorkflowHistorieDto::status)
                .containsExactly(DossierStatus.CONCEPT, DossierStatus.INGEDIEND, DossierStatus.TOEGEWEZEN);
        assertThat(administratie.search(id.toString(), null, PageRequest.of(0, 10))).singleElement()
                .satisfies(dto -> assertThat(dto.status()).isEqualTo(DossierStatus.TOEGEWEZEN));
    }

    @Test
    void indieningZonderAuthenticatieLegtSysteemVastZonderBsn() {
        UUID id = testData.maakCompleetDossier();
        SecurityContextHolder.clearContext();
        intake.dienIn(id);
        assertThat(workflow.findWorkflow(id).historie()).last().satisfies(h -> {
            assertThat(h.status()).isEqualTo(DossierStatus.INGEDIEND);
            assertThat(h.medewerker()).isEqualTo("systeem");
        });
    }

    @Test
    void indieningDoorBurgerBewaartGeenBsnInHistorie() {
        UUID id = testData.maakCompleetDossier();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("999990020", "nvt",
                List.of(new SimpleGrantedAuthority("ROLE_BURGER"))));
        intake.dienIn(id);
        assertThat(workflow.findWorkflow(id).historie()).last()
                .extracting(WorkflowHistorieDto::medewerker).isEqualTo("burger");
    }

    @Test
    void medewerkerZonderGeldigeIdentiteitWordtSysteem() {
        UUID id = testData.maakCompleetDossier();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("onbekend", "nvt",
                List.of(new SimpleGrantedAuthority("ROLE_BEHEER"))));
        intake.dienIn(id);
        assertThat(workflow.findWorkflow(id).historie()).last()
                .extracting(WorkflowHistorieDto::medewerker).isEqualTo("systeem");
    }

    @Test
    void gemigreerdConceptMetBehandelaarVereistBevestigdeHertoewijzingNaIndienen() {
        UUID id = testData.maakCompleetDossier();
        entityManager.flush();
        jdbc.update("UPDATE huwelijksdossiers SET behandelaar = ? WHERE uuid = ?", "oude-behandelaar", id);
        entityManager.clear();

        assertThat(workflow.findWorkflow(id).status()).isEqualTo(DossierStatus.CONCEPT);
        intake.dienIn(id);
        assertThat(workflow.findWorkflow(id).status()).isEqualTo(DossierStatus.INGEDIEND);
        assertThat(workflow.findWorkflow(id).behandelaar()).isEqualTo("oude-behandelaar");
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(id, "nieuwe-behandelaar", null))))
                .isInstanceOf(IllegalStateException.class);
        workflow.wijsToe(List.of(new ToewijzingDto(id, "nieuwe-behandelaar", "oude-behandelaar")));
        assertThat(workflow.findWorkflow(id).status()).isEqualTo(DossierStatus.TOEGEWEZEN);
    }
}
