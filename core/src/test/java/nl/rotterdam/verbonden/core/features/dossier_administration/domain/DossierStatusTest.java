package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;

import static nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

class DossierStatusTest {
    @Test
    void volledigeOvergangsmatrix() {
        Map<DossierStatus, Set<DossierStatus>> toegestaan = Map.of(
                CONCEPT, EnumSet.of(INGEDIEND, GEANNULEERD),
                INGEDIEND, EnumSet.of(TOEGEWEZEN, GEANNULEERD),
                TOEGEWEZEN, EnumSet.of(IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_BETALING,
                        WACHT_OP_CEREMONIE, AKTE_PASSEREN, AKTE_GEPASSEERD, GEANNULEERD),
                IN_BEHANDELING, EnumSet.of(TOEGEWEZEN, WACHT_OP_AANVULLING, WACHT_OP_BETALING, WACHT_OP_CEREMONIE, GEANNULEERD),
                WACHT_OP_AANVULLING, EnumSet.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_BETALING, WACHT_OP_CEREMONIE, GEANNULEERD),
                WACHT_OP_BETALING, EnumSet.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_CEREMONIE, GEANNULEERD),
                WACHT_OP_CEREMONIE, EnumSet.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_BETALING, AKTE_PASSEREN, GEANNULEERD),
                AKTE_PASSEREN, EnumSet.of(AKTE_GEPASSEERD),
                AKTE_GEPASSEERD, EnumSet.of(TOEGEWEZEN, IN_BEHANDELING, WACHT_OP_AANVULLING,
                        WACHT_OP_BETALING, WACHT_OP_CEREMONIE, AKTE_PASSEREN, GEANNULEERD),
                GEANNULEERD, EnumSet.noneOf(DossierStatus.class));
        for (DossierStatus bron : values()) {
            assertThat(bron.kanOvergaanNaar(null)).isFalse();
            for (DossierStatus doel : values()) {
                assertThat(bron.kanOvergaanNaar(doel)).as("%s -> %s", bron, doel)
                        .isEqualTo(toegestaan.get(bron).contains(doel));
            }
        }
        assertThat(EnumSet.allOf(DossierStatus.class).stream().filter(DossierStatus::kanToewijzen))
                .containsExactlyInAnyOrder(INGEDIEND, IN_BEHANDELING, WACHT_OP_AANVULLING, WACHT_OP_BETALING, WACHT_OP_CEREMONIE);
    }

    @Test
    void betaalmutatiesZijnAlleenBijActieveIngediendeDossiersMogelijk() {
        assertThat(DossierStatus.BETAALMUTATIES_MOGELIJK)
                .containsExactlyInAnyOrderElementsOf(EnumSet.complementOf(EnumSet.of(CONCEPT, GEANNULEERD)));
        assertThat(DossierStatus.ACTIEF).containsExactlyInAnyOrderElementsOf(EnumSet.complementOf(EnumSet.of(GEANNULEERD)));
    }
}
