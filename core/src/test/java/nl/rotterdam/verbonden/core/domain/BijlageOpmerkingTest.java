package nl.rotterdam.verbonden.core.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BijlageOpmerkingTest {

    @Test
    void constructor_verwijdertSpatiesAanBeginEnEinde() {
        assertThat(new BijlageOpmerking("  Paspoort van de getuige ").getValue())
                .isEqualTo("Paspoort van de getuige");
    }

    @Test
    void constructor_staatMaximaleLengteToe() {
        String opmerking = "a".repeat(BijlageOpmerking.MAX_LENGTE);

        assertThat(new BijlageOpmerking(opmerking).getValue()).isEqualTo(opmerking);
    }

    @Test
    void constructor_weigertTeLangeOpmerking() {
        assertThatThrownBy(() -> new BijlageOpmerking("a".repeat(BijlageOpmerking.MAX_LENGTE + 1)))
                .isInstanceOf(BijlageOpmerkingOngeldigException.class)
                .hasMessageContaining("te lang");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\t\n"})
    void constructor_weigertLegeOpmerking(String opmerking) {
        assertThatThrownBy(() -> new BijlageOpmerking(opmerking))
                .isInstanceOf(BijlageOpmerkingOngeldigException.class);
    }
}
