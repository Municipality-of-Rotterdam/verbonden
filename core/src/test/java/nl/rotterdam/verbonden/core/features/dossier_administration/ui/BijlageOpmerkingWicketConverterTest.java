package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;
import org.apache.wicket.util.convert.ConversionException;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BijlageOpmerkingWicketConverterTest {

    private static final Locale NEDERLAND = Locale.forLanguageTag("nl-NL");

    private final BijlageOpmerkingWicketConverter converter = new BijlageOpmerkingWicketConverter();

    @Test
    void convertToObject_maaktOpmerking() {
        assertThat(converter.convertToObject(" Paspoort van de getuige ", NEDERLAND))
                .isEqualTo(new BijlageOpmerking("Paspoort van de getuige"));
    }

    @Test
    void convertToObject_geeftNullVoorLegeInvoer() {
        assertThat(converter.convertToObject("  ", NEDERLAND)).isNull();
    }

    @Test
    void convertToObject_weigertTeLangeOpmerking() {
        assertThatThrownBy(() -> converter.convertToObject("a".repeat(BijlageOpmerking.MAX_LENGTE + 1), NEDERLAND))
                .isInstanceOf(ConversionException.class);
    }
}
