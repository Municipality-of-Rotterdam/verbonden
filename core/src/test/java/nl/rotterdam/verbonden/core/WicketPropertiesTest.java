package nl.rotterdam.verbonden.core;

import nl.rotterdam.verbonden.core.integration_test.BaseWicketTest;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Wicket leest een gewoon {@code .properties}-bestand als ISO-8859-1: een é of ë uit een UTF-8-bestand komt dan
 * verminkt op de pagina. Een {@code .utf8.properties}-bestand leest Wicket als UTF-8.
 */
class WicketPropertiesTest extends BaseWicketTest {

    @Test
    void propertiesNaastDeJavacodeZijnUtf8() throws IOException {
        try (Stream<Path> bestanden = Files.walk(Path.of("src/main/java"))) {
            List<String> nietUtf8 = bestanden.map(Path::toString)
                    .filter(naam -> naam.endsWith(".properties") && !naam.endsWith(".utf8.properties"))
                    .toList();
            assertThat(nietUtf8).as("hernoem naar *.utf8.properties").isEmpty();
        }
    }

    @Test
    void lettersMetAccentKomenGoedDoor() {
        assertThat(application.getResourceSettings().getLocalizer().getString("intake.step.dedag", null))
                .isEqualTo("Dé dag");
        assertThat(application.getResourceSettings().getLocalizer().getString("jullie.gegevens.partner.uitnodigen.kopieren.mislukt", null))
                .startsWith("Kopiëren");
    }
}
