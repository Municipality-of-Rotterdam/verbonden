package nl.rotterdam.verbonden.core.persistence;

import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BijlageOpmerkingAttributeConverterTest {

    private final BijlageOpmerkingAttributeConverter converter = new BijlageOpmerkingAttributeConverter();

    @Test
    void zetOmTussenBijlageOpmerkingEnString() {
        BijlageOpmerking opmerking = new BijlageOpmerking("Paspoort van de getuige");

        assertThat(converter.convertToDatabaseColumn(opmerking)).isEqualTo("Paspoort van de getuige");
        assertThat(converter.convertToEntityAttribute("Paspoort van de getuige")).isEqualTo(opmerking);
    }

    @Test
    void zetNullOm() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }
}
