package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;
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
        UUID id = ingediendDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        workflow.wijzigStatus(id, DossierStatus.IN_BEHANDELING);

        assertThat(workflow.findWorkflow(id).historie()).containsExactly(
                new WorkflowHistorieDto(DossierStatus.CONCEPT, "burger", dag.atTime(12, 0), null),
                new WorkflowHistorieDto(DossierStatus.INGEDIEND, "beheerder", dag.atTime(12, 0), null),
                new WorkflowHistorieDto(DossierStatus.TOEGEWEZEN, "beheerder", dag.atTime(12, 0), "123"),
                new WorkflowHistorieDto(DossierStatus.IN_BEHANDELING, "beheerder", dag.atTime(12, 0), null));
        assertThat(intake.findStatus(id)).isEqualTo(DossierStatus.IN_BEHANDELING);
    }

    @Test
    void filterEnBeschikbareBehandelaars() {
        UUID a = ingediendDossier();
        UUID b = testData.maakCompleetDossier(new BurgerServiceNummer("999990007"), new BurgerServiceNummer("999990019"));
        intake.dienIn(b);
        workflow.wijsToe(List.of(new ToewijzingDto(a, "100", null), new ToewijzingDto(b, "200", null)));
        assertThat(workflow.findBehandelaars()).contains("100", "200");
        assertThat(workflow.search("", null, BehandelaarFilter.SPECIFIEK, "100", PageRequest.of(0, 20)))
                .extracting(ListDossierDto::dossierId).containsExactly(a);
        assertThat(workflow.count("", null, BehandelaarFilter.SPECIFIEK, "100")).isEqualTo(1);
        assertThat(workflow.search(b.toString(), null, BehandelaarFilter.SPECIFIEK, "100", PageRequest.of(0, 20))).isEmpty();
    }

    /** Een concept heeft nog geen gekozen achternaam; het is toch te vinden op de achternaam uit de BRP. */
    @Test
    void zoekenOpAchternaamVindtOokEenConceptZonderGekozenAchternaam() {
        UUID concept = maakDossier("999990032");

        assertThat(workflow.search("dëhlano", null, BehandelaarFilter.ALLE_DOSSIERS, null, PageRequest.of(0, 20)))
                .extracting(ListDossierDto::dossierId).contains(concept);
        assertThat(workflow.count("dëhlano", null, BehandelaarFilter.ALLE_DOSSIERS, null)).isPositive();
    }

    @Test
    void behandelaarFilterModesAreExactAndKeepPaginationCountsConsistent() {
        String zoekterm = "9999";
        long alleVoor = workflow.count(zoekterm, null, BehandelaarFilter.ALLE_DOSSIERS, null);
        long geenVoor = workflow.count(zoekterm, null, BehandelaarFilter.GEEN_BEHANDELAAR, null);
        long toegewezenVoor = workflow.count(zoekterm, null, BehandelaarFilter.ALLE_BEHANDELAARS, null);
        long sentinelVoor = workflow.count(zoekterm, null, BehandelaarFilter.SPECIFIEK, "ALLE_DOSSIERS");
        long geenSentinelVoor = workflow.count(zoekterm, null, BehandelaarFilter.SPECIFIEK, "GEEN_BEHANDELAAR");

        testData.maakBeschikbaarheidVoorKleinHuwelijk();
        UUID alleDossiersId = ingediendDossier("999900006", "999900018");
        UUID geenBehandelaarId = ingediendDossier("999900031", "999900043");
        UUID specifiekId = ingediendDossier("999900055", "999900067");
        UUID onbehandeldId = ingediendDossier("999900079", "999900080");
        workflow.wijsToe(List.of(
                new ToewijzingDto(alleDossiersId, "ALLE_DOSSIERS", null),
                new ToewijzingDto(geenBehandelaarId, "GEEN_BEHANDELAAR", null),
                new ToewijzingDto(specifiekId, "SPECIFIEK", null)));

        assertThat(workflow.count(zoekterm, null, BehandelaarFilter.ALLE_DOSSIERS, null)).isEqualTo(alleVoor + 4);
        assertThat(workflow.count(zoekterm, null, BehandelaarFilter.GEEN_BEHANDELAAR, null)).isEqualTo(geenVoor + 1);
        assertThat(workflow.count(zoekterm, null, BehandelaarFilter.ALLE_BEHANDELAARS, null)).isEqualTo(toegewezenVoor + 3);
        assertThat(workflow.count(zoekterm, null, BehandelaarFilter.SPECIFIEK, "ALLE_DOSSIERS")).isEqualTo(sentinelVoor + 1);
        assertThat(workflow.count(zoekterm, null, BehandelaarFilter.SPECIFIEK, "GEEN_BEHANDELAAR"))
                .isEqualTo(geenSentinelVoor + 1);

        var firstPage = workflow.search(zoekterm, null, BehandelaarFilter.ALLE_DOSSIERS, null, PageRequest.of(0, 2));
        var secondPage = workflow.search(zoekterm, null, BehandelaarFilter.ALLE_DOSSIERS, null, PageRequest.of(1, 2));
        assertThat(firstPage).hasSize(2);
        assertThat(secondPage).hasSize(2);
        assertThat(firstPage).extracting(ListDossierDto::dossierId)
                .doesNotContainAnyElementsOf(secondPage.stream().map(ListDossierDto::dossierId).toList());

        assertThat(workflow.search(alleDossiersId.toString(), null, BehandelaarFilter.SPECIFIEK, "ALLE_DOSSIERS",
                PageRequest.of(0, 20))).extracting(ListDossierDto::dossierId).containsExactly(alleDossiersId);
        assertThat(workflow.search(geenBehandelaarId.toString(), null, BehandelaarFilter.SPECIFIEK, "GEEN_BEHANDELAAR",
                PageRequest.of(0, 20))).extracting(ListDossierDto::dossierId).containsExactly(geenBehandelaarId);
        assertThat(workflow.search(specifiekId.toString(), null, BehandelaarFilter.ALLE_BEHANDELAARS, null,
                PageRequest.of(0, 20))).extracting(ListDossierDto::dossierId).containsExactly(specifiekId);
        assertThat(workflow.search(onbehandeldId.toString(), null, BehandelaarFilter.GEEN_BEHANDELAAR, null,
                PageRequest.of(0, 20))).extracting(ListDossierDto::dossierId).containsExactly(onbehandeldId);
        assertThat(workflow.count(specifiekId.toString(), null, BehandelaarFilter.SPECIFIEK, "ALLE_DOSSIERS")).isZero();
    }

    @Test
    void balieAanmaakLegtMedewerkerVast() {
        klok.zetOp(LocalDate.of(2026, 12, 31));
        UUID id = administratie.create(new CreateBalieDossierDto(AanmaakKanaal.BALIE,
                RegistratieType.HUWELIJK, huwelijkstypeId(intake, CeremonieSoort.KLEIN),
                new BurgerServiceNummer("999990007"), new BurgerServiceNummer("999990019"),
                null, null, null, null, CeremonieTaal.NEDERLANDS, 4));
        assertThat(workflow.findWorkflow(id).historie()).containsExactly(
                new WorkflowHistorieDto(DossierStatus.CONCEPT, "beheerder", LocalDate.of(2026, 12, 31).atTime(12, 0), null));
    }

    @Test
    void bevestigingEnOvergangNaarToegewezenZijnVerplicht() {
        UUID id = ingediendDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "100", null)));
        workflow.wijzigStatus(id, DossierStatus.IN_BEHANDELING);
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(id, "200", null))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(id, "200", "oud"))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> workflow.wijzigStatus(id, DossierStatus.TOEGEWEZEN))
                .isInstanceOf(IllegalStateException.class);
        workflow.wijsToe(List.of(new ToewijzingDto(id, "200", "100")));
        assertThat(workflow.findWorkflow(id).behandelaar()).isEqualTo("200");
    }

    @Test
    void burgerEnRollozeGebruikerMetGelijkNummerKunnenStatusNietWijzigen() {
        UUID id = ingediendDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        logIn("123", "BURGER");
        assertThatThrownBy(() -> workflow.wijzigStatus(id, DossierStatus.IN_BEHANDELING))
                .isInstanceOf(AccessDeniedException.class);
        logIn("123");
        assertThatThrownBy(() -> workflow.wijzigStatus(id, DossierStatus.IN_BEHANDELING))
                .isInstanceOf(AccessDeniedException.class);
        logIn("123", Roles.BABS);
        assertThatThrownBy(() -> workflow.wijzigStatus(id, DossierStatus.IN_BEHANDELING))
                .isInstanceOf(AccessDeniedException.class);
        logIn("123", Roles.MEDEWERKER);
        workflow.wijzigStatus(id, DossierStatus.IN_BEHANDELING);
    }

    @Test
    void zonderBehandelaar_magElkeBackofficeRolAnnuleren() {
        UUID id = ingediendDossier();
        logIn("123", Roles.BABS);
        assertThatThrownBy(() -> administratie.annuleer(id)).isInstanceOf(AccessDeniedException.class);
        logIn("123", Roles.MEDEWERKER);

        administratie.annuleer(id);

        assertThat(workflow.findWorkflow(id).status()).isEqualTo(DossierStatus.GEANNULEERD);
    }

    @Test
    void metBehandelaar_magEenAndereMedewerkerNietAnnuleren() {
        UUID id = ingediendDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "999", null)));
        logIn("123", Roles.MEDEWERKER);

        assertThatThrownBy(() -> administratie.annuleer(id)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void behandelaar_wordtZonderSpatiesInKleineLettersVastgelegdEnHerkend() {
        UUID id = ingediendDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, " JDoe1 ", null)));
        assertThat(workflow.findWorkflow(id).behandelaar()).isEqualTo("jdoe1");
        assertThat(workflow.findBehandelaars()).contains("jdoe1").doesNotContain("JDoe1", " JDoe1 ");

        logIn("JDOE1", Roles.MEDEWERKER);
        workflow.wijzigStatus(id, DossierStatus.IN_BEHANDELING);

        assertThat(workflow.findWorkflow(id).status()).isEqualTo(DossierStatus.IN_BEHANDELING);
        logIn("456", Roles.WERKVERDELER);
        workflow.wijsToe(List.of(new ToewijzingDto(id, "piet", "JDOE1")));
        assertThat(workflow.findWorkflow(id).behandelaar()).isEqualTo("piet");
    }

    @Test
    void alleenWerkverdelerOfBeheerKanToewijzen() {
        UUID id = ingediendDossier();
        logIn("123", Roles.MEDEWERKER);
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null))))
                .isInstanceOf(AccessDeniedException.class);
        logIn("456", Roles.WERKVERDELER);
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        logIn("456", Roles.WERKVERDELER);
        assertThatThrownBy(() -> workflow.wijzigStatus(id, DossierStatus.IN_BEHANDELING))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void refreshBewaartNietGeflushteWijzigingenBinnenDezelfdeTransactie() {
        UUID id = testData.maakConceptDossier();
        intake.updateIntake(id, new ChangeIntakeDto(RegistratieType.GEREGISTREERD_PARTNERSCHAP, huwelijkstypeId(intake, CeremonieSoort.KLEIN), null));
        workflow.wijzigStatus(id, DossierStatus.GEANNULEERD);
        assertThat(intake.findByDossierId(id).registratieType()).isEqualTo(RegistratieType.GEREGISTREERD_PARTNERSCHAP);
    }

    @Test
    void workflowAnnulerenEnBestaandeRouteZijnConsistent() {
        UUID a = maakDossier("999990007");
        UUID b = maakDossier("999990019");
        workflow.wijzigStatus(a, DossierStatus.GEANNULEERD);
        administratie.annuleer(b);
        for (UUID id : List.of(a, b)) {
            assertThat(intake.findStatus(id)).isEqualTo(DossierStatus.GEANNULEERD);
            assertThat(workflow.findWorkflow(id).status()).isEqualTo(DossierStatus.GEANNULEERD);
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
            assertThat(h.status()).isEqualTo(DossierStatus.GEANNULEERD);
            assertThat(h.medewerker()).isEqualTo("burger");
        });
        assertThatThrownBy(() -> workflow.wijsToe(List.of(new ToewijzingDto(eigen, "123", null))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void uitnodigingKanAktePasserenNietAnnuleren() {
        UUID eigen = ingediendDossier();
        UUID ander = maakDossier("999990019");
        workflow.wijsToe(List.of(new ToewijzingDto(eigen, "123", null)));
        workflow.wijzigStatus(eigen, DossierStatus.AKTE_PASSEREN);
        BurgerServiceNummer bsn = CompleetDossierTestData.BSN_PARTNER_1;
        assertThat(intake.resolveAccess(ander, bsn).scenario())
                .isEqualTo(DossierAccessOutcome.Scenario.INVITATION_BLOCKED);
        assertThatThrownBy(() -> intake.acceptInvitation(ander, bsn)).isInstanceOf(IllegalStateException.class);
        assertThat(workflow.findWorkflow(eigen).status()).isEqualTo(DossierStatus.AKTE_PASSEREN);
        assertThat(intake.findStatus(eigen)).isEqualTo(DossierStatus.AKTE_PASSEREN);
    }

    @Test
    void aktePasserenBlokkeertOokBestaandeAnnuleerroute() {
        UUID id = ingediendDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        workflow.wijzigStatus(id, DossierStatus.AKTE_PASSEREN);
        assertThatThrownBy(() -> administratie.annuleer(id)).isInstanceOf(IllegalStateException.class);
        workflow.wijzigStatus(id, DossierStatus.AKTE_GEPASSEERD);
    }

    @Test
    void aktePasseren_kanAanEenAndereMedewerkerWordenToegewezenOmTeControleren() {
        UUID id = ingediendDossier();
        workflow.wijsToe(List.of(new ToewijzingDto(id, "123", null)));
        workflow.wijzigStatus(id, DossierStatus.AKTE_PASSEREN);

        workflow.wijsToe(List.of(new ToewijzingDto(id, "456", "123")));

        var resultaat = workflow.findWorkflow(id);
        assertThat(resultaat.status()).isEqualTo(DossierStatus.TOEGEWEZEN);
        assertThat(resultaat.behandelaar()).isEqualTo("456");
        assertThat(resultaat.historie().getLast().behandelaar()).isEqualTo("456");
    }

    @Test
    void workflowAnnulerenGeeftSlotEnPartnerVrij() {
        UUID id = testData.maakCompleetDossier();
        var slot = intake.findByDossierId(id).datumTijdHuwelijk();
        UUID ander = maakDossier("999990056");
        assertThat(intake.findAllBeschikbareSlots(ander)).doesNotContain(slot);
        workflow.wijzigStatus(id, DossierStatus.GEANNULEERD);
        assertThat(intake.findAllBeschikbareSlots(ander)).contains(slot);
        assertThat(intake.findDossierIdByBsn(CompleetDossierTestData.BSN_PARTNER_1)).isEmpty();
    }

    private UUID ingediendDossier() {
        UUID id = testData.maakCompleetDossier();
        intake.dienIn(id);
        return id;
    }

    private UUID ingediendDossier(String bsn1, String bsn2) {
        UUID id = testData.maakCompleetDossier(new BurgerServiceNummer(bsn1), new BurgerServiceNummer(bsn2));
        intake.dienIn(id);
        return id;
    }

    private UUID maakDossier(String bsn) {
        return intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, huwelijkstypeId(intake, CeremonieSoort.KLEIN), null,
                new BurgerServiceNummer(bsn)));
    }

    private void logIn(String id, String... rollen) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(id, "nvt",
                Arrays.stream(rollen).map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList()));
    }
}
