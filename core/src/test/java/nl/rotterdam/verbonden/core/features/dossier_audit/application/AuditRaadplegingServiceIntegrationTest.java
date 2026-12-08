package nl.rotterdam.verbonden.core.features.dossier_audit.application;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditDetails;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditRegelDto;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditZoekopdracht;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditZoekresultaat;
import nl.rotterdam.verbonden.core.features.dossier_audit.repository.DossierAuditRepository;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.InstelbareKlok;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import nl.rotterdam.verbonden.core.persistence.DossierAuditEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Het auditlog raadplegen: alleen met de rol AUDIT, en elke raadpleging komt zelf ook in het auditlog.
 */
@VerbondenIntegrationTest
@Transactional
class AuditRaadplegingServiceIntegrationTest {

    @Autowired
    private AuditRaadplegingService auditRaadplegingService;

    @Autowired
    private DossierAuditService dossierAuditService;

    @Autowired
    private DossierAuditRepository dossierAuditRepository;

    @Autowired
    private InstelbareKlok klok;

    @Autowired
    private CompleetDossierTestData testData;

    @AfterEach
    void ruimOp() {
        klok.zetTerug();
        SecurityContextHolder.clearContext();
    }

    static Stream<String> andereRollen() {
        return Roles.ALLE.stream().filter(rol -> !rol.equals(Roles.AUDIT));
    }

    @ParameterizedTest
    @MethodSource("andereRollen")
    void zonderRolAudit_geenToegang(String rol) {
        alsGebruiker("medewerker", rol);

        assertThatThrownBy(() -> auditRaadplegingService.zoek(AuditZoekopdracht.alles()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> auditRaadplegingService.exporteer(AuditZoekopdracht.alles()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> auditRaadplegingService.controleerHashKeten(null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> auditRaadplegingService.zoekDossiers("999990020"))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(auditgebruik()).isEmpty();
    }

    @Test
    void zoekDossiers_opBsn_vindtHetDossierEnLegtHetZoekenVastZonderZoekterm() {
        UUID dossierId = testData.maakConceptDossier();
        alsGebruiker("auditor", Roles.AUDIT);

        List<AuditDossierDto> dossiers = auditRaadplegingService.zoekDossiers(
                " " + CompleetDossierTestData.BSN_PARTNER_1.getValue() + " ");

        assertThat(dossiers).extracting(AuditDossierDto::dossierId).contains(dossierId);
        assertThat(dossiers).filteredOn(dossier -> dossier.dossierId().equals(dossierId)).singleElement()
                .satisfies(dossier -> assertThat(dossier.naamPartner1()).isNotBlank());
        assertThat(auditgebruik()).singleElement().satisfies(regel -> {
            assertThat(regel.getActie()).isEqualTo(AuditActie.DOSSIERS_OPGEZOCHT_VOOR_AUDIT);
            assertThat(regel.getActie().getLabel()).isEqualTo("Dossiers opgezocht voor audit");
            assertThat(regel.getDossierUuid()).isNull();
            assertThat(regel.getDetails()).contains(dossierId.toString())
                    .doesNotContain(CompleetDossierTestData.BSN_PARTNER_1.getValue());
        });
    }

    @Test
    void zoekDossiers_legeZoekterm_geeftNietsEnLegtNietsVast() {
        alsGebruiker("auditor", Roles.AUDIT);

        assertThat(auditRaadplegingService.zoekDossiers(" ")).isEmpty();
        assertThat(auditgebruik()).isEmpty();
    }

    @Test
    void zoek_opDossier_geeftAlleenDatDossierNieuwsteEerst() {
        UUID dossierId = UUID.randomUUID();
        legVast("jan", dossierId, AuditActie.DOSSIER_BEKEKEN);
        legVast("jan", dossierId, AuditActie.NOTITIE_TOEGEVOEGD);
        legVast("jan", UUID.randomUUID(), AuditActie.DOSSIER_BEKEKEN);
        alsGebruiker("auditor", Roles.AUDIT);

        AuditZoekresultaat resultaat = auditRaadplegingService.zoek(new AuditZoekopdracht(dossierId, null, null, null));

        assertThat(resultaat.totaal()).isEqualTo(2);
        assertThat(resultaat.regels()).extracting(AuditRegelDto::actie)
                .containsExactly(AuditActie.NOTITIE_TOEGEVOEGD, AuditActie.DOSSIER_BEKEKEN);
        assertThat(resultaat.regels()).allMatch(regel -> regel.medewerker().equals("jan"));
    }

    @Test
    void zoek_opMedewerkerEnPeriode() {
        UUID dossierId = UUID.randomUUID();
        klok.zetOp(LocalDate.of(2026, 3, 1));
        legVast("jan", dossierId, AuditActie.DOSSIER_BEKEKEN);
        klok.zetOp(LocalDate.of(2026, 3, 2));
        legVast("jan", dossierId, AuditActie.DOSSIER_BEKEKEN);
        legVast("piet", dossierId, AuditActie.DOSSIER_BEKEKEN);
        klok.zetOp(LocalDate.of(2026, 3, 3));
        legVast("jan", dossierId, AuditActie.DOSSIER_BEKEKEN);
        alsGebruiker("auditor", Roles.AUDIT);

        AuditZoekresultaat resultaat = auditRaadplegingService.zoek(new AuditZoekopdracht(
                dossierId, " jan ", LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 2)));

        assertThat(resultaat.regels()).singleElement().satisfies(regel -> {
            assertThat(regel.medewerker()).isEqualTo("jan");
            assertThat(regel.tijdstip().toLocalDate()).isEqualTo(LocalDate.of(2026, 3, 2));
        });
    }

    @Test
    void zoek_legtHetZoekenVastZonderDossier() {
        UUID dossierId = UUID.randomUUID();
        legVast("jan", dossierId, AuditActie.DOSSIER_BEKEKEN);
        alsGebruiker("auditor", Roles.AUDIT);

        auditRaadplegingService.zoek(new AuditZoekopdracht(dossierId, "jan", LocalDate.of(2026, 1, 1), null));

        assertThat(auditgebruik()).singleElement().satisfies(regel -> {
            assertThat(regel.getActie()).isEqualTo(AuditActie.AUDITLOG_DOORZOCHT);
            assertThat(regel.getMedewerker()).isEqualTo("auditor");
            assertThat(regel.getDossierUuid()).isNull();
            assertThat(regel.getDetails()).contains(dossierId.toString(), "\"medewerker\"", "2026-01-01",
                    "\"aantal\"");
            assertThat(regel.getHash()).isNotNull();
        });
    }

    @Test
    void telRegistraties_teltAlleenHetDossierEnNietHetGebruikVanHetAuditlog() {
        UUID dossierId = UUID.randomUUID();
        legVast("jan", dossierId, AuditActie.DOSSIER_BEKEKEN);
        legVast("jan", dossierId, AuditActie.NOTITIE_TOEGEVOEGD);
        legVast("jan", UUID.randomUUID(), AuditActie.DOSSIER_BEKEKEN);
        alsGebruiker("auditor", Roles.AUDIT);
        auditRaadplegingService.zoek(new AuditZoekopdracht(dossierId, null, null, null));

        assertThat(dossierAuditService.telRegistraties(dossierId)).isEqualTo(2);
    }

    @Test
    void zoekenDoorAuditor_teltNietMeeBijHetDossier() {
        UUID dossierId = UUID.randomUUID();
        legVast("jan", dossierId, AuditActie.DOSSIER_BEKEKEN);
        alsGebruiker("auditor", Roles.AUDIT);

        auditRaadplegingService.zoek(new AuditZoekopdracht(dossierId, null, null, null));

        assertThat(auditRaadplegingService.zoek(new AuditZoekopdracht(dossierId, null, null, null)).totaal())
                .isEqualTo(1);
    }

    @Test
    void exporteer_geeftCsvMetAlleRegelsOudsteEerstEnLegtDatVast() {
        UUID dossierId = UUID.randomUUID();
        legVast("jan", dossierId, AuditActie.DOSSIER_BEKEKEN);
        alsGebruiker("jan", Roles.BEHEER);
        dossierAuditService.registreer(dossierId, AuditActie.NOTITIE_TOEGEVOEGD, AuditDetails.vanId(7));
        alsGebruiker("auditor", Roles.AUDIT);

        String csv = new String(auditRaadplegingService.exporteer(new AuditZoekopdracht(dossierId, null, null, null)),
                StandardCharsets.UTF_8);

        List<String> regels = csv.lines().toList();
        assertThat(regels.getFirst()).isEqualTo("\uFEFFid;tijdstip;medewerker;actie;dossier;details;hash");
        assertThat(regels).hasSize(3);
        assertThat(regels.get(1)).contains(";jan;DOSSIER_BEKEKEN;" + dossierId + ";;");
        // Aanhalingstekens in de JSON verdubbeld, het veld ertussen
        assertThat(regels.get(2)).contains(";NOTITIE_TOEGEVOEGD;" + dossierId + ";\"{\"\"id\"\":7}\";");
        assertThat(auditgebruik()).singleElement()
                .extracting(DossierAuditEntity::getActie).isEqualTo(AuditActie.AUDITLOG_GEEXPORTEERD);
    }

    @Test
    void exporteer_maaktFormulesOnschadelijk() {
        UUID dossierId = UUID.randomUUID();
        legVast("=HYPERLINK(\"x\";\"y\")", dossierId, AuditActie.DOSSIER_BEKEKEN);
        alsGebruiker("auditor", Roles.AUDIT);

        String csv = new String(auditRaadplegingService.exporteer(new AuditZoekopdracht(dossierId, null, null, null)),
                StandardCharsets.UTF_8);

        assertThat(csv).contains(";\"'=HYPERLINK(\"\"x\"\";\"\"y\"\")\";");
    }

    private void legVast(String medewerker, UUID dossierId, AuditActie actie) {
        alsGebruiker(medewerker, Roles.MEDEWERKER);
        dossierAuditService.registreer(dossierId, actie);
    }

    /** De regels die het gebruik van het auditlog zelf vastleggen, in volgorde. */
    private static final Set<AuditActie> AUDITGEBRUIK = EnumSet.of(AuditActie.DOSSIERS_OPGEZOCHT_VOOR_AUDIT,
            AuditActie.AUDITLOG_DOORZOCHT, AuditActie.AUDITLOG_GEEXPORTEERD, AuditActie.HASHKETEN_GECONTROLEERD);

    private List<DossierAuditEntity> auditgebruik() {
        return dossierAuditRepository.findAll().stream()
                .filter(regel -> AUDITGEBRUIK.contains(regel.getActie()))
                .filter(regel -> regel.getMedewerker().equals("auditor") || regel.getMedewerker().equals("medewerker"))
                .sorted(Comparator.comparing(DossierAuditEntity::getId))
                .toList();
    }

    private static void alsGebruiker(String naam, String rol) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                naam, null, List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
    }
}
