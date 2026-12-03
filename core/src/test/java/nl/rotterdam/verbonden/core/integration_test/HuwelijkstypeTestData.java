package nl.rotterdam.verbonden.core.integration_test;

import nl.rotterdam.verbonden.core.features.marriage_intake.application.MarriageIntakeService;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieSoort;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;

public final class HuwelijkstypeTestData {

    private HuwelijkstypeTestData() {
    }

    public static long huwelijkstypeId(MarriageIntakeService service, CeremonieSoort soort) {
        return service.findAllMarriageTypes().stream()
                .filter(type -> type.soort() == soort)
                .mapToLong(IntakeMarriageTypeDto::id)
                .findFirst().orElseThrow();
    }
}
