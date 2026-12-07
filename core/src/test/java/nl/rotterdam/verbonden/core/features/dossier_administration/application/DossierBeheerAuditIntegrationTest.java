package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.Emailadres;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeExtrasDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangePartnerDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.CreateDossierNotitieDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailGetuigeDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DetailPartnerDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.DossierDetailDto;
import nl.rotterdam.verbonden.core.features.dossier_audit.application.DossierAuditService;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.features.dossier_audit.repository.DossierAuditRepository;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.PartnerGegevensDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import nl.rotterdam.verbonden.core.persistence.DossierAuditEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static nl.rotterdam.verbonden.core.integration_test.HuwelijkstypeTestData.huwelijkstypeId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Wat {@link DossierAdministrationService} in het auditlog vastlegt: per handeling een regel, bij persoonsgegevens
 * alleen welke velden zijn gewijzigd.
 */
@VerbondenIntegrationTest
@Transactional
@WithMockUser(username = "medewerker", roles = Roles.BEHEER)
class DossierBeheerAuditIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private DossierAdministrationService dossierAdministrationService;

    @Autowired
    private DossierAuditService dossierAuditService;

    @Autowired
    private MarriageIntakeService marriageIntakeService;

    @Autowired
    private DossierAuditRepository dossierAuditRepository;

    @Autowired
    private CompleetDossierTestData testData;

    @Test
    void updatePartner_legtAlleenDeGewijzigdeVeldenVastZonderWaarden() {
        UUID dossierId = testData.maakConceptDossier();
        PartnerGegevensDto partner = partner(dossierId, 1);

        dossierAdministrationService.updatePartner(dossierId, new ChangePartnerDto(1, partner.versie(),
                partner.gekozenAchternaam(), partner.telefoonnummer(), new Emailadres("nieuw@example.com"),
                null, null));

        DossierAuditEntity regel = enige(dossierId, AuditActie.PARTNER_GEWIJZIGD);
        assertThat(regel.getMedewerker()).isEqualTo("medewerker");
        assertThat(wijzigingen(regel)).containsExactly(Map.of("veld", "partner1.emailadres"));
        assertThat(regel.getDetails()).doesNotContain("nieuw@example.com");
    }

    @Test
    void updateGetuigen_legtPerGetuigeDeGewijzigdeVeldenVastZonderWaarden() {
        UUID dossierId = testData.maakCompleetDossier();
        List<DetailGetuigeDto> getuigen = dossierAdministrationService.findDetail(dossierId).getuigen();
        BurgerServiceNummer bsn = new BurgerServiceNummer("999990019");

        dossierAdministrationService.updateGetuigen(dossierId, getuigen.stream()
                .map(g -> new ChangeGetuigeDto(g.volgnummer(), g.naam(), g.voornamen(), g.achternaam(),
                        g.geboortedatum(), g.postcode(), g.woonplaats(), g.land(), g.volgnummer() == 1 ? bsn : g.bsn()))
                .toList());

        DossierAuditEntity regel = enige(dossierId, AuditActie.GETUIGEN_GEWIJZIGD);
        assertThat(wijzigingen(regel)).containsExactly(Map.of("veld", "getuige1.bsn"));
        assertThat(regel.getDetails()).doesNotContain(bsn.getValue(), getuigen.getFirst().naam());
    }

    @Test
    void updateAfspraak_legtOudeEnNieuweDatumVast() {
        UUID dossierId = testData.maakCompleetDossier();
        LocalDateTime huidig = dossierAdministrationService.findDetail(dossierId).datumTijdHuwelijk();
        LocalDateTime nieuw = marriageIntakeService.findAllBeschikbareSlots(dossierId).stream()
                .filter(slot -> !slot.toLocalDate().equals(huidig.toLocalDate()))
                .findFirst()
                .orElseThrow();

        dossierAdministrationService.updateAfspraak(dossierId, nieuw.toLocalDate(), nieuw.toLocalTime());

        assertThat(wijzigingen(enige(dossierId, AuditActie.AFSPRAAK_GEWIJZIGD))).contains(Map.of(
                "veld", "datum",
                "oud", huidig.toLocalDate().toString(),
                "nieuw", nieuw.toLocalDate().toString()));
    }

    @Test
    void updateCeremonie_legtOudeEnNieuweWaardeVast() {
        UUID dossierId = testData.maakCompleetDossier();
        DossierDetailDto detail = dossierAdministrationService.findDetail(dossierId);

        dossierAdministrationService.updateCeremonie(dossierId, new ChangeCeremonieDto(RegistratieType.HUWELIJK,
                huwelijkstypeId(marriageIntakeService, CeremonieSoort.KLEIN), CeremonieTaal.NEDERLANDS,
                detail.aantalBezoekers() + 1, null, null));

        assertThat(wijzigingen(enige(dossierId, AuditActie.CEREMONIE_GEWIJZIGD))).contains(Map.of(
                "veld", "aantalBezoekers",
                "oud", String.valueOf(detail.aantalBezoekers()),
                "nieuw", String.valueOf(detail.aantalBezoekers() + 1)));
    }

    @Test
    void updateExtras_legtOudeEnNieuweWaardeVast() {
        UUID dossierId = testData.maakConceptDossier();
        ChangeExtrasDto voor = dossierAdministrationService.findDetail(dossierId).extraKeuzes();

        dossierAdministrationService.updateExtras(dossierId, new ChangeExtrasDto(!voor.ringenUitwisselen(),
                voor.muziek(), voor.trouwboekjeId(), voor.internationaleAkte()));

        assertThat(wijzigingen(enige(dossierId, AuditActie.EXTRAS_GEWIJZIGD))).containsExactly(Map.of(
                "veld", "ringenUitwisselen",
                "oud", String.valueOf(voor.ringenUitwisselen()),
                "nieuw", String.valueOf(!voor.ringenUitwisselen())));
    }

    @Test
    void indienenBeoordelenEnAnnuleren_wordenVastgelegd() {
        UUID dossierId = testData.maakCompleetDossier();

        dossierAdministrationService.dienIn(dossierId);
        dossierAdministrationService.accepteer(dossierId);
        dossierAdministrationService.annuleer(dossierId);

        enige(dossierId, AuditActie.DOSSIER_INGEDIEND);
        enige(dossierId, AuditActie.DOSSIER_GEACCEPTEERD);
        assertThat(wijzigingen(enige(dossierId, AuditActie.DOSSIER_GEANNULEERD))).containsExactly(Map.of(
                "veld", "status",
                "oud", DossierStatus.GEACCEPTEERD.name(),
                "nieuw", DossierStatus.GEANNULEERD.name()));
    }

    @Test
    void notitie_legtHetIdVastEnNietDeTekst() {
        UUID dossierId = testData.maakConceptDossier();

        long notitieId = dossierAdministrationService.createNotitie(dossierId,
                new CreateDossierNotitieDto("Paar belt terug over de getuigen"));

        DossierAuditEntity regel = enige(dossierId, AuditActie.NOTITIE_TOEGEVOEGD);
        assertThat(JSON.readValue(regel.getDetails(), Map.class)).isEqualTo(Map.of("id", (int) notitieId));
    }

    @Test
    void mislukteHandeling_komtNietInHetAuditlog() {
        UUID dossierId = testData.maakConceptDossier();

        assertThatThrownBy(() -> dossierAdministrationService.accepteer(dossierId));

        assertThat(dossierAuditRepository.findByDossierUuidAndActie(dossierId, AuditActie.DOSSIER_GEACCEPTEERD))
                .isEmpty();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void registreer_buitenEenTransactie_wordtGeweigerd() {
        // Anders kan een inzage of wijziging slagen zonder regel in het auditlog
        assertThatThrownBy(() -> dossierAuditService.registreer(UUID.randomUUID(), AuditActie.DOSSIER_BEKEKEN))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private DossierAuditEntity enige(UUID dossierId, AuditActie actie) {
        List<DossierAuditEntity> regels = dossierAuditRepository.findByDossierUuidAndActie(dossierId, actie);
        assertThat(regels).as("regels met %s", actie).hasSize(1);
        return regels.getFirst();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> wijzigingen(DossierAuditEntity regel) {
        return (List<Map<String, Object>>) JSON.readValue(regel.getDetails(), Map.class).get("wijzigingen");
    }

    private PartnerGegevensDto partner(UUID dossierId, int volgorde) {
        return dossierAdministrationService.findDetail(dossierId).partners().stream()
                .map(DetailPartnerDto::gegevens)
                .filter(p -> p.volgorde() == volgorde)
                .findFirst()
                .orElseThrow();
    }
}
