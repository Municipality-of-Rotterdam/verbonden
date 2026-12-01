package nl.rotterdam.verbonden.core.features.marriage_intake.application;

import java.util.List;
import java.util.UUID;
import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.domain.PersonFullName;
import nl.rotterdam.verbonden.core.features.babs_administration.application.BabsAdministrationService;
import nl.rotterdam.verbonden.core.features.babs_administration.domain.CreateBabsDto;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ChangeCeremonieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.*;
import nl.rotterdam.verbonden.core.integration_test.CompleetDossierTestData;
import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.*;

@VerbondenIntegrationTest
@Transactional
class BabsKeuzeIntegrationTest {
    @Autowired private BabsKeuzeService service;
    @Autowired private BabsAdministrationService babsService;
    @Autowired private MarriageIntakeService intake;
    @Autowired private CompleetDossierTestData testData;
    @Autowired private DossierAdministrationService administratie;

    private UUID groot() {
        return intake.create(new CreateDossierDto(RegistratieType.HUWELIJK, CeremonieSoort.GROOT, null,
                CompleetDossierTestData.BSN_PARTNER_1));
    }

    private long babs(String naam, boolean actief) {
        return babsService.create(new CreateBabsDto(new PersonFullName(naam), null, null, actief, null, null, List.of()));
    }

    @Test
    void alleBabsenEnGeordendeVoorkeuren() {
        UUID dossier = groot();
        long eerste = babs("Eerste Ambtenaar", false);
        long tweede = babs("Tweede Ambtenaar", true);
        long derde = babs("Derde Ambtenaar", false);
        assertThat(service.vindAlleBabsen()).extracting(BabsKeuzeDto::id).contains(eerste, tweede, derde);
        service.wijzigAlsBurger(dossier, CompleetDossierTestData.BSN_PARTNER_1,
                new ChangeBabsVoorkeurenDto(false, List.of(derde, eerste, tweede)));
        assertThat(service.vindVoorkeuren(dossier).voorkeuren()).extracting(BabsKeuzeDto::id)
                .containsExactly(derde, eerste, tweede);
        assertThat(intake.findByDossierId(dossier).babsVoorkeuren().omschrijving())
                .isEqualTo("Derde Ambtenaar, Eerste Ambtenaar, Tweede Ambtenaar");
    }

    @Test
    void eigenToewijzingVervaltBijAndereKeuzeReguliereBlijft() {
        UUID dossier = groot();
        long id = babs("Ambtenaar Een", true);
        service.wijzigAlsMedewerker(dossier, new ChangeBabsVoorkeurenDto(true, List.of()));
        service.wijsToe(dossier, null, true, service.vindVoorkeuren(dossier).versie());
        service.wijzigAlsMedewerker(dossier, new ChangeBabsVoorkeurenDto(false, List.of(id)));
        assertThat(service.vindVoorkeuren(dossier).toegewezenEigen()).isFalse();
        assertThat(service.vindVoorkeuren(dossier).toegewezen()).isNull();
        service.wijsToe(dossier, id, false, service.vindVoorkeuren(dossier).versie());
        service.wijzigAlsMedewerker(dossier, new ChangeBabsVoorkeurenDto(true, List.of()));
        assertThat(service.vindVoorkeuren(dossier).toegewezen().id()).isEqualTo(id);
        assertThat(service.vindVoorkeuren(dossier).voorkeuren()).isEmpty();
    }

    @Test
    void dubbeleOnbekendeEnOngeoorloofdeKeuzesWordenGeweigerd() {
        UUID dossier = groot();
        long id = babs("Ambtenaar Twee", false);
        assertThatThrownBy(() -> service.wijzigAlsMedewerker(dossier, new ChangeBabsVoorkeurenDto(false, List.of(id, id))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.wijzigAlsMedewerker(dossier, new ChangeBabsVoorkeurenDto(false, List.of(Long.MAX_VALUE))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.wijzigAlsMedewerker(dossier, new ChangeBabsVoorkeurenDto(false, List.of(1L, 2L, 3L, 4L))))
                .isInstanceOf(IllegalArgumentException.class);
        long versie = service.vindVoorkeuren(dossier).versie();
        assertThatThrownBy(() -> service.wijsToe(dossier, null, true, versie)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.wijzigAlsBurger(dossier, new BurgerServiceNummer("999990032"),
                new ChangeBabsVoorkeurenDto(true, List.of()))).isInstanceOf(IllegalArgumentException.class);
        assertThat(service.vindVoorkeuren(dossier).voorkeuren()).isEmpty();
    }

    @Test
    void kleineCeremonieKanReguliereToewijzingMaarGeenVoorkeur() {
        UUID dossier = testData.maakConceptDossier();
        long id = babs("Ambtenaar Drie", false);
        service.wijsToe(dossier, id, false, service.vindVoorkeuren(dossier).versie());
        assertThat(service.vindVoorkeuren(dossier).toegewezen().id()).isEqualTo(id);
        administratie.updateCeremonie(dossier, new ChangeCeremonieDto(RegistratieType.HUWELIJK,
                CeremonieSoort.MIDDELGROOT, CeremonieTaal.NEDERLANDS, 6));
        assertThat(service.vindVoorkeuren(dossier).toegewezen().id()).isEqualTo(id);
        assertThatThrownBy(() -> service.wijzigAlsBurger(dossier, CompleetDossierTestData.BSN_PARTNER_1,
                new ChangeBabsVoorkeurenDto(true, List.of()))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void burgerKanNaIndienenNietWijzigen() {
        UUID dossier = testData.maakCompleetDossier();
        intake.dienIn(dossier);
        assertThatThrownBy(() -> service.wijzigAlsBurger(dossier, CompleetDossierTestData.BSN_PARTNER_1,
                new ChangeBabsVoorkeurenDto(true, List.of()))).isInstanceOf(DossierNietWijzigbaarException.class);
    }
}
