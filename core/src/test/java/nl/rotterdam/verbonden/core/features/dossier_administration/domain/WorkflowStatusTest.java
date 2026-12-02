package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static nl.rotterdam.verbonden.core.features.dossier_administration.domain.WorkflowStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

class WorkflowStatusTest {
    @Test
    void volledigeOvergangsmatrix() {
        Map<WorkflowStatus, Set<WorkflowStatus>> toegestaan = Map.of(
                NIEUW, EnumSet.of(TOEGEWEZEN, GEANNULEERD),
                TOEGEWEZEN, EnumSet.of(IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_BETALING,
                        WACHT_OP_CEREMONIE, AKTE_PASSEREN, AKTE_GEPASSEERD, GEANNULEERD),
                IN_BEHANDELING, EnumSet.of(TOEGEWEZEN, WACHT_OP_AANVULLING, WACHT_OP_BETALING, WACHT_OP_CEREMONIE, GEANNULEERD),
                WACHT_OP_AANVULLING, EnumSet.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_BETALING, WACHT_OP_CEREMONIE, GEANNULEERD),
                WACHT_OP_BETALING, EnumSet.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_CEREMONIE, GEANNULEERD),
                WACHT_OP_CEREMONIE, EnumSet.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_BETALING, AKTE_PASSEREN, GEANNULEERD),
                AKTE_PASSEREN, EnumSet.of(AKTE_GEPASSEERD),
                AKTE_GEPASSEERD, EnumSet.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_AANVULLING,
                        WACHT_OP_BETALING, WACHT_OP_CEREMONIE, AKTE_PASSEREN, GEANNULEERD),
                GEANNULEERD, EnumSet.noneOf(WorkflowStatus.class));
        for (WorkflowStatus bron : values()) {
            for (WorkflowStatus doel : values()) {
                assertThat(bron.kanOvergaanNaar(doel)).as("%s -> %s", bron, doel)
                        .isEqualTo(toegestaan.get(bron).contains(doel));
            }
        }
        assertThat(EnumSet.allOf(WorkflowStatus.class).stream().filter(WorkflowStatus::kanToewijzen))
                .containsExactlyInAnyOrder(NIEUW, IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_BETALING, WACHT_OP_CEREMONIE);
    }
}
