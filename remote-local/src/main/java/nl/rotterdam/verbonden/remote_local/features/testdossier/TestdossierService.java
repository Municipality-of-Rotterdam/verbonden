package nl.rotterdam.verbonden.remote_local.features.testdossier;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.BeschikbareLocatieDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CreateDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveExtrasDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.SaveGetuigenDto;
import nl.rotterdam.verbonden.remote_local.MockTestpersonen;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * Maakt lokaal in één stap een testdossier, met twee vrije {@link MockTestpersonen} als partners. Gebruikt dezelfde
 * services als de burger, zodat het dossier er net zo uitziet als een echt dossier.
 */
@Service
public class TestdossierService {

    private final MarriageIntakeService marriageIntakeService;

    TestdossierService(MarriageIntakeService marriageIntakeService) {
        this.marriageIntakeService = marriageIntakeService;
    }

    /** De ceremonies waaruit een testdossier kan kiezen. */
    public List<IntakeMarriageTypeDto> findAllHuwelijkstypen() {
        return marriageIntakeService.findAllMarriageTypes().stream()
                .filter(IntakeMarriageTypeDto::active)
                .toList();
    }

    /**
     * @return het id van het nieuwe dossier
     * @throws TestdossierNietMogelijkException als er geen vrije testpersonen of tijdsloten zijn
     */
    @Transactional
    public UUID createTestdossier(CreateTestdossierDto dto) {
        List<BurgerServiceNummer> partners = vrijeTestpersonen();
        IntakeMarriageTypeDto huwelijkstype = findAllHuwelijkstypen().stream()
                .filter(t -> t.id() == dto.huwelijkstypeId())
                .findFirst()
                .orElseThrow(() -> new TestdossierNietMogelijkException("Onbekende ceremonie."));

        UUID dossierId = marriageIntakeService.create(new CreateDossierDto(RegistratieType.HUWELIJK,
                huwelijkstype.id(), huwelijkstype.locatieId(), partners.get(0)));
        marriageIntakeService.slaTaalOp(dossierId, CeremonieTaal.NEDERLANDS);
        if (huwelijkstype.locatieId() == null) {
            marriageIntakeService.kiesLocatie(dossierId, eersteBeheerdeLocatie(dossierId));
        }
        if (dto.internationaleAkte()) {
            marriageIntakeService.slaExtrasOp(dossierId, new SaveExtrasDto(false, false, null, true));
        }
        if (dto.status() == TestdossierStatus.CONCEPT_INCOMPLEET) {
            return dossierId;
        }

        LocalDateTime slot = marriageIntakeService.findAllBeschikbareSlots(dossierId).stream()
                .findFirst()
                .orElseThrow(() -> new TestdossierNietMogelijkException(
                        "Er is geen vrij tijdslot voor " + huwelijkstype.titel()
                                + ". Voeg in beheer een beschikbaarheid toe op de trouwlocatie."));
        marriageIntakeService.slaAfspraakOp(dossierId, slot.toLocalDate(), slot.toLocalTime());
        marriageIntakeService.acceptInvitation(dossierId, partners.get(1));
        String achternaam = MockTestpersonen.personen().get(partners.get(0).getValue()).achternaam();
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 1, achternaam);
        marriageIntakeService.slaPartnerGegevensOp(dossierId, 2, achternaam);
        marriageIntakeService.slaGetuigenOp(dossierId, IntStream.rangeClosed(1, huwelijkstype.soort().getAantalGetuigen())
                .mapToObj(i -> new SaveGetuigenDto(i, "Getuige " + i))
                .toList());
        marriageIntakeService.slaAantalBezoekersOp(dossierId, huwelijkstype.soort().getMinAantalBezoekers());
        marriageIntakeService.markeerExtrasDoorlopen(dossierId);

        if (dto.status() == TestdossierStatus.INGEDIEND) {
            marriageIntakeService.dienIn(dossierId);
        }
        return dossierId;
    }

    private List<BurgerServiceNummer> vrijeTestpersonen() {
        List<BurgerServiceNummer> vrij = MockTestpersonen.personen().keySet().stream()
                .map(BurgerServiceNummer::new)
                .filter(bsn -> marriageIntakeService.findDossierIdByBsn(bsn).isEmpty())
                .limit(2)
                .toList();
        if (vrij.size() < 2) {
            throw new TestdossierNietMogelijkException(
                    "Alle testpersonen staan al in een actief dossier. Annuleer een paar oude testdossiers.");
        }
        return vrij;
    }

    private long eersteBeheerdeLocatie(UUID dossierId) {
        return marriageIntakeService.findBeschikbareLocaties(dossierId).stream()
                .filter(locatie -> !locatie.vrijeLocatie())
                .map(BeschikbareLocatieDto::id)
                .findFirst()
                .orElseThrow(() -> new TestdossierNietMogelijkException("Er is geen trouwlocatie voor deze ceremonie."));
    }
}
