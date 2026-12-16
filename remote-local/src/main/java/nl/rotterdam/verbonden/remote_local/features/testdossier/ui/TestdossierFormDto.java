package nl.rotterdam.verbonden.remote_local.features.testdossier.ui;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.IntakeMarriageTypeDto;
import nl.rotterdam.verbonden.remote_local.features.testdossier.TestdossierStatus;

import java.io.Serializable;

public class TestdossierFormDto implements Serializable {

    private IntakeMarriageTypeDto huwelijkstype;
    private TestdossierStatus status = TestdossierStatus.CONCEPT_COMPLEET;
    private boolean internationaleAkte;

    public IntakeMarriageTypeDto getHuwelijkstype() {
        return huwelijkstype;
    }

    public void setHuwelijkstype(IntakeMarriageTypeDto huwelijkstype) {
        this.huwelijkstype = huwelijkstype;
    }

    public TestdossierStatus getStatus() {
        return status;
    }

    public void setStatus(TestdossierStatus status) {
        this.status = status;
    }

    public boolean isInternationaleAkte() {
        return internationaleAkte;
    }

    public void setInternationaleAkte(boolean internationaleAkte) {
        this.internationaleAkte = internationaleAkte;
    }
}
