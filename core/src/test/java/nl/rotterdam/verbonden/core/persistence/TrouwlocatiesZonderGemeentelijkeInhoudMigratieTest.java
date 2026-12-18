package nl.rotterdam.verbonden.core.persistence;

import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@VerbondenIntegrationTest
@Transactional
class TrouwlocatiesZonderGemeentelijkeInhoudMigratieTest {

    private static final String GEMEENTELIJKE_INHOUD = "db/migration/V2026.12.03.16.02__trouwlocaties_data.sql";
    private static final String OPSCHONING =
            "db/migration/V2026.12.15.15.55__trouwlocaties_zonder_gemeentelijke_inhoud.sql";

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void haaltOmschrijvingFotoEnInformatielinkUitV2026_12_03_16_02Weg() {
        zetGemeentelijkeInhoud();

        voerUit(OPSCHONING);

        for (String naam : new String[]{"Burgerzaal", "Felicitatiekamer", "Trouwzaal 1", "Trouwzaal 2"}) {
            assertThat(locatie(naam))
                    .as(naam)
                    .containsEntry("foto_url", null)
                    .containsEntry("omschrijving", null)
                    .containsEntry("detail_url", null);
        }
        assertThat(jdbc.queryForObject("SELECT omschrijving FROM trouwlocaties WHERE vrije_locatie", String.class))
                .isEqualTo("De ceremonie vindt plaats op een locatie die u zelf kiest. "
                        + "De locatiegegevens worden per dossier vastgelegd.");
    }

    @Test
    void laatWatInBeheerIsAangepastStaan() {
        zetGemeentelijkeInhoud();
        jdbc.update("""
                UPDATE trouwlocaties
                SET omschrijving = 'Aangepast in beheer', foto_url = '/eigen/foto.webp',
                    detail_url = 'https://example.org/trouwzaal'
                WHERE naam = 'Trouwzaal 1'
                """);
        jdbc.update("UPDATE trouwlocaties SET omschrijving = 'Eigen tekst' WHERE vrije_locatie");

        voerUit(OPSCHONING);

        assertThat(locatie("Trouwzaal 1"))
                .containsEntry("omschrijving", "Aangepast in beheer")
                .containsEntry("foto_url", "/eigen/foto.webp")
                .containsEntry("detail_url", "https://example.org/trouwzaal");
        assertThat(jdbc.queryForObject("SELECT omschrijving FROM trouwlocaties WHERE vrije_locatie", String.class))
                .isEqualTo("Eigen tekst");
    }

    private Map<String, Object> locatie(String naam) {
        return jdbc.queryForMap("SELECT foto_url, omschrijving, detail_url FROM trouwlocaties WHERE naam = ?", naam);
    }

    /** Zet de trouwlocaties terug zoals V2026.12.03.16.02 ze achterliet; dat script zoekt nog op de oude namen. */
    private void zetGemeentelijkeInhoud() {
        jdbc.update("UPDATE trouwlocaties SET naam = replace(naam, 'Trouwzaal ', 'Trouwzaal') WHERE naam LIKE 'Trouwzaal _'");
        voerUit(GEMEENTELIJKE_INHOUD);
    }

    private void voerUit(String script) {
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource(script));
            return null;
        });
    }
}
