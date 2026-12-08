package nl.rotterdam.verbonden.core.persistence;

import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

@VerbondenIntegrationTest
@Transactional
class VastAantalBezoekersMigratieTest {

    @Autowired
    private JdbcTemplate jdbc;

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void pastAlleenConceptenVanKleineCeremoniesAan(boolean heeftHuwelijkstype) throws IOException {
        jdbc.execute("CREATE TEMP TABLE huwelijkstypen (id BIGINT, soort VARCHAR(50)) ON COMMIT DROP");
        jdbc.execute("INSERT INTO huwelijkstypen VALUES (1, 'KLEIN'), (2, 'GROOT')");
        jdbc.execute("CREATE TEMP TABLE huwelijksdossiers (id BIGINT, ceremonie_soort VARCHAR(50), huwelijkstype_id BIGINT, "
                + "taal VARCHAR(50), status VARCHAR(50), aantal_bezoekers INTEGER) ON COMMIT DROP");
        jdbc.execute("INSERT INTO huwelijksdossiers VALUES "
                + "(1, 'KLEIN', 1, 'NEDERLANDS', 'CONCEPT', 10), "
                + "(2, 'KLEIN', 1, 'ANDERS', 'CONCEPT', 10), "
                + "(3, 'GROOT', 2, 'ANDERS', 'CONCEPT', 10), "
                + "(4, 'KLEIN', 1, 'ANDERS', 'INGEDIEND', 10)");
        if (heeftHuwelijkstype) {
            jdbc.execute("ALTER TABLE huwelijksdossiers DROP COLUMN ceremonie_soort");
        } else {
            jdbc.execute("ALTER TABLE huwelijksdossiers DROP COLUMN huwelijkstype_id");
        }

        jdbc.execute(new ClassPathResource("db/migration/V2026.12.02.09.18__vast_aantal_bezoekers_kleine_ceremonie.sql")
                .getContentAsString(StandardCharsets.UTF_8));

        assertThat(jdbc.queryForList("SELECT aantal_bezoekers FROM huwelijksdossiers ORDER BY id", Integer.class))
                .containsExactly(4, 5, 10, 10);
    }
}
