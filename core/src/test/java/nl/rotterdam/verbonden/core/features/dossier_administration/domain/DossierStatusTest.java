package nl.rotterdam.verbonden.core.features.dossier_administration.domain;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
                AKTE_PASSEREN, EnumSet.of(TOEGEWEZEN, AKTE_GEPASSEERD),
                AKTE_GEPASSEERD, EnumSet.noneOf(DossierStatus.class),
                GEANNULEERD, EnumSet.noneOf(DossierStatus.class));
        assertThat(toegestaan.keySet()).containsExactlyInAnyOrder(values());
        for (DossierStatus bron : values()) {
            assertThat(bron.volgendeStatussen()).as("Vervolgstatussen voor %s", bron)
                    .containsExactlyInAnyOrderElementsOf(toegestaan.get(bron));
            assertThat(bron.kanOvergaanNaar(null)).isFalse();
            for (DossierStatus doel : values()) {
                assertThat(bron.kanOvergaanNaar(doel)).as("%s -> %s", bron, doel)
                        .isEqualTo(toegestaan.get(bron).contains(doel));
            }
        }
        assertThatThrownBy(() -> CONCEPT.volgendeStatussen().add(CONCEPT))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void eigenschappenZijnVoorElkeStatusExplicietVastgelegd() {
        record Eigenschappen(boolean actief, boolean toewijsbaar) {}
        Map<DossierStatus, Eigenschappen> eigenschappen = Map.of(
                CONCEPT, new Eigenschappen(true, false),
                INGEDIEND, new Eigenschappen(true, true),
                TOEGEWEZEN, new Eigenschappen(true, true),
                IN_BEHANDELING, new Eigenschappen(true, true),
                WACHT_OP_AANVULLING, new Eigenschappen(true, true),
                WACHT_OP_BETALING, new Eigenschappen(true, true),
                WACHT_OP_CEREMONIE, new Eigenschappen(true, true),
                AKTE_PASSEREN, new Eigenschappen(true, true),
                AKTE_GEPASSEERD, new Eigenschappen(true, false),
                GEANNULEERD, new Eigenschappen(false, false));
        assertThat(eigenschappen.keySet()).containsExactlyInAnyOrder(values());
        for (DossierStatus status : values()) {
            Eigenschappen verwacht = eigenschappen.get(status);
            assertThat(status.isActief()).as("%s actief", status).isEqualTo(verwacht.actief());
            assertThat(status.kanToewijzen()).as("%s toewijsbaar", status).isEqualTo(verwacht.toewijsbaar());
            assertThat(DossierStatus.ACTIEVE_STATUSSEN.contains(status)).as("%s in ACTIEVE_STATUSSEN", status)
                    .isEqualTo(verwacht.actief());
        }
        assertThatThrownBy(() -> DossierStatus.ACTIEVE_STATUSSEN.add(GEANNULEERD))
                .isInstanceOf(UnsupportedOperationException.class);
    }


    @ParameterizedTest
    @EnumSource(value = DossierStatus.class, names = {"CONCEPT", "GEANNULEERD"}, mode = EnumSource.Mode.EXCLUDE)
    void betaalmutatiesZijnAlleenBijActieveIngediendeDossiersMogelijk(DossierStatus status) {
        assertThat(status.isBetaalmutatieMogelijk()).as("Betaalmutatie mogelijk voor %s", status).isTrue();
    }

    @Test
    void betaalmutatieToevoegen_kanBijEenConceptBehalveNaImport() {
        assertThat(CONCEPT.isBetaalmutatieToevoegenMogelijk(AanmaakKanaal.VIDEO)).isTrue();
        assertThat(CONCEPT.isBetaalmutatieToevoegenMogelijk(AanmaakKanaal.IMPORT)).isFalse();
        assertThat(INGEDIEND.isBetaalmutatieToevoegenMogelijk(AanmaakKanaal.IMPORT)).isTrue();
        assertThat(GEANNULEERD.isBetaalmutatieToevoegenMogelijk(AanmaakKanaal.VIDEO)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = DossierStatus.class, names = {"CONCEPT", "GEANNULEERD"}, mode = EnumSource.Mode.INCLUDE)
    void betaalmutatiesZijnBijAndereIngediendeDossiersNietMogelijk(DossierStatus status) {
        assertThat(status.isBetaalmutatieMogelijk()).as("Betaalmutatie niet mogelijk voor %s", status).isFalse();
    }
}
