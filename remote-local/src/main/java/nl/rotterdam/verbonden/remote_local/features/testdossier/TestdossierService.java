package nl.rotterdam.verbonden.remote_local.features.testdossier;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.remote_local.MockTestpersonen;

import java.util.List;
import java.util.UUID;

/**
 * Maakt lokaal in één stap een testdossier, met twee vrije {@link MockTestpersonen} als partners. Een interface,
 * zodat de pagina hem via {@code @SpringBean} kan krijgen.
 */
public interface TestdossierService {

    /** De ceremonies waaruit een testdossier kan kiezen. */
    List<IntakeMarriageTypeDto> findAllHuwelijkstypen();

    /**
     * @return het id van het nieuwe dossier
     * @throws TestdossierNietMogelijkException als er geen vrije testpersonen of tijdsloten zijn
     */
    UUID createTestdossier(CreateTestdossierDto dto);
}
