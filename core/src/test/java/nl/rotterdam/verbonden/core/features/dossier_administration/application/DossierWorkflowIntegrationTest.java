package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.*;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.*;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "beheerder", roles = Roles.BEHEER)
class DossierWorkflowIntegrationTest {
    @Autowired private DossierWorkflowService workflow;
    @Autowired private DossierAdministrationService administratie;
    @Autowired private MarriageIntakeService intake;
    @Autowired private CompleetDossierTestData testData;
    @Autowired private InstelbareKlok klok;

    @AfterEach
    void resetKlok() {
        klok.zetTerug();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-12-28", "2026-12-29", "2026-12-30", "2026-12-31",
            "2027-01-01", "2027-01-02", "2027-01-03", "2027-02-01"})
    void aanmaakEnWijzigingenLeggenKlokEnActorVast(String datum) {
        LocalDate dag = LocalDate.parse(datum);
        klok.zetOp(dag);
        UUID id = testData.maakConceptDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        workflow.wijzigStatus(id, WorkflowStatus.IN_BEHANDELING);

        assertThat(workflow.findWorkflow(id).historie()).containsExactly(
                new WorkflowHistorieDto(WorkflowStatus.NIEUW, "burger", dag.atTime(12, 0), null),
                new WorkflowHistorieDto(WorkflowStatus.TOEGEWEZEN, "beheerder", dag.atTime(12, 0), "123"),
                new WorkflowHistorieDto(WorkflowStatus.IN_BEHANDELING, "beheerder", dag.atTime(12, 0), null));
        assertThat(intake.findStatus(id)).isEqualTo(DossierStatus.CONCEPT);
    }

    @Test
    void filterEnBeschikbareBehandelaars() {
        UUID a = maakDossier("999990007");
        UUID b = maakDossier("999990019");
        workflow.wijsToe(List.of(new ToewijzingDto(a, "100", null), new ToewijzingDto(b, "200", null)));
        assertThat(workflow.findBehandelaars()).contains("100", "200");
        assertThat(workflow.search("", "100", PageRequest.of(0, 20)).getContent())
                .extracting(ListDossierDto::dossierId).containsExactly(a);
        assertThat(workflow.count("", "100")).isEqualTo(1);
        assertThat(workflow.search(b.toString(), "100", PageRequest.of(0, 20))).isEmpty();
    }

    @Test
    void balieAanmaakLegtMedewerkerVast() {
        klok.zetOp(LocalDate.of(2026, 12, 31));
        UUID id = administratie.create(new CreateBalieDossierDto(AanmaakKanaal.BALIE,
                RegistratieType.HUWELIJK, CeremonieSoort.KLEIN, new BurgerServiceNummer("999990007"),
                new BurgerServiceNummer("999990019"), null, null));
        assertThat(workflow.findWorkflow(id).historie()).containsExactly(
                new WorkflowHistorieDto(WorkflowStatus.NIEUW, "beheerder", LocalDate.of(2026, 12, 31).atTime(12, 0), null));
    }

    @Test
    void bevestigingEnOvergangNaarToegewezenZijnVerplicht() {
        UUID id = testData.maakConceptDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "100", null)));
        workflow.wijzigStatus(id, WorkflowStatus.IN_BEHANDELING);
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(id, "200", null))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(id, "200", "oud"))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> workflow.wijzigStatus(id, WorkflowStatus.TOEGEWEZEN))
                .isInstanceOf(IllegalStateException.class);
        workflow.wijsToe(List.of(new ToewijzingDto(id, "200", "100")));
        assertThat(workflow.findWorkflow(id).behandelaar()).isEqualTo("200");
    }

    @Test
    void burgerEnRollozeGebruikerMetGelijkNummerKunnenStatusNietWijzigen() {
        UUID id = testData.maakConceptDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        logIn("123", "BURGER");
        assertThatThrownBy(() -> workflow.wijzigStatus(id, WorkflowStatus.IN_BEHANDELING))
                .isInstanceOf(AccessDeniedException.class);
        logIn("123");
        assertThatThrownBy(() -> workflow.wijzigStatus(id, WorkflowStatus.IN_BEHANDELING))
                .isInstanceOf(AccessDeniedException.class);
        logIn("123", Roles.BABS);
        assertThatThrownBy(() -> workflow.wijzigStatus(id, WorkflowStatus.IN_BEHANDELING))
                .isInstanceOf(AccessDeniedException.class);
        logIn("123", Roles.MEDEWERKER);
        workflow.wijzigStatus(id, WorkflowStatus.IN_BEHANDELING);
    }

    @Test
    void alleenWerkverdelerOfBeheerKanToewijzen() {
        UUID id = testData.maakConceptDossier();
        logIn("123", Roles.MEDEWERKER);
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null))))
                .isInstanceOf(AccessDeniedException.class);
        logIn("456", Roles.WERKVERDELER);
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        logIn("456", Roles.WERKVERDELER);
        assertThatThrownBy(() -> workflow.wijzigStatus(id, WorkflowStatus.IN_BEHANDELING))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void refreshBewaartNietGeflushteWijzigingenBinnenDezelfdeTransactie() {
        UUID id = testData.maakConceptDossier();
        intake.updateIntake(id, new ChangeIntakeDto(RegistratieType.GEREGISTREERD_PARTNERSCHAP, CeremonieSoort.KLEIN, null));
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        assertThat(intake.findByDossierId(id).registratieType()).isEqualTo(RegistratieType.GEREGISTREERD_PARTNERSCHAP);
    }

    @Test
    void workflowAnnulerenEnBestaandeRouteZijnConsistent() {
        UUID a = maakDossier("999990007");
        UUID b = maakDossier("999990019");
        workflow.wijzigStatus(a, WorkflowStatus.GEANNULEERD);
        administratie.annuleer(b);
        for (UUID id : List.of(a, b)) {
            assertThat(intake.findStatus(id)).isEqualTo(DossierStatus.GEANNULEERD);
            assertThat(workflow.findWorkflow(id).status()).isEqualTo(WorkflowStatus.GEANNULEERD);
            assertThat(workflow.findWorkflow(id).historie()).last()
                    .extracting(WorkflowHistorieDto::medewerker).isEqualTo("beheerder");
            assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null))))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    void uitnodigingAnnuleertConceptZonderBsnInHistorie() {
        UUID eigen = maakDossier("999990007");
        UUID ander = maakDossier("999990019");
        intake.acceptInvitation(ander, new BurgerServiceNummer("999990007"));
        assertThat(intake.findStatus(eigen)).isEqualTo(DossierStatus.GEANNULEERD);
        assertThat(workflow.findWorkflow(eigen).historie()).last().satisfies(h -> {
            assertThat(h.status()).isEqualTo(WorkflowStatus.GEANNULEERD);
            assertThat(h.medewerker()).isEqualTo("burger");
        });
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(eigen, "123", null))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void uitnodigingKanAktePasserenNietAnnuleren() {
        UUID eigen = maakDossier("999990007");
        UUID ander = maakDossier("999990019");
        workflow.wijsToe(List.of(new ToewijzingDto(eigen, "123", null)));
        workflow.wijzigStatus(eigen, WorkflowStatus.AKTE_PASSEREN);
        BurgerServiceNummer bsn = new BurgerServiceNummer("999990007");
        assertThat(intake.resolveAccess(ander, bsn).scenario())
                .isEqualTo(DossierAccessOutcome.Scenario.INVITATION_BLOCKED);
        assertThatThrownBy(() -> intake.acceptInvitation(ander, bsn)).isInstanceOf(IllegalStateException.class);
        assertThat(workflow.findWorkflow(eigen).status()).isEqualTo(WorkflowStatus.AKTE_PASSEREN);
        assertThat(intake.findStatus(eigen)).isEqualTo(DossierStatus.CONCEPT);
    }

    @Test
    void aktePasserenBlokkeertOokBestaandeAnnuleerroute() {
        UUID id = testData.maakConceptDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        workflow.wijzigStatus(id, WorkflowStatus.AKTE_PASSEREN);
        assertThatThrownBy(() -> administratie.annuleer(id)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(id, "456", "123"))))
                .isInstanceOf(IllegalStateException.class);
        workflow.wijzigStatus(id, WorkflowStatus.AKTE_GEPASSEERD);
    }

    @Test
    void workflowAnnulerenGeeftSlotEnPartnerVrij() {
        UUID id = testData.maakCompleetDossier();
        var slot = intake.findByDossierId(id).datumTijdHuwelijk();
        UUID ander = maakDossier("999990056");
        assertThat(intake.findAllBeschikbareSlots(ander)).doesNotContain(slot);
        workflow.wijzigStatus(id, WorkflowStatus.GEANNULEERD);
        assertThat(intake.findAllBeschikbareSlots(ander)).contains(slot);
        assertThat(intake.findDossierIdByBsn(CompleetDossierTestData.BSN_PARTNER_1)).isEmpty();
    }

    private UUID maakDossier(String bsn) {
        return intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.KLEIN, null,
                new BurgerServiceNummer(bsn)));
    }

    private void logIn(String id, String... rollen) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(id, "nvt",
                Arrays.stream(rollen).map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList()));
    }
}
