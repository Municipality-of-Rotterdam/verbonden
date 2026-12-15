package nl.rotterdam.verbonden.core.persistence;

import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@VerbondenIntegrationTest
@Transactional
class VastAantalBezoekersMigratieTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void pastAlleenConceptenVanKleineCeremoniesAan() {
        jdbc.execute("CREATE TEMP TABLE huwelijkstypen (id BIGINT, soort VARCHAR(50)) ON COMMIT DROP");
        jdbc.execute("INSERT INTO huwelijkstypen VALUES (1, 'KLEIN'), (2, 'GROOT')");
        jdbc.execute("CREATE TEMP TABLE huwelijksdossiers (id BIGINT, huwelijkstype_id BIGINT, taal VARCHAR(50), "
                + "status VARCHAR(50), aantal_bezoekers INTEGER) ON COMMIT DROP");
        jdbc.execute("INSERT INTO huwelijksdossiers VALUES "
                + "(1, 1, 'NEDERLANDS', 'CONCEPT', 10), "
                + "(2, 1, 'ANDERS', 'CONCEPT', 10), "
                + "(3, 2, 'ANDERS', 'CONCEPT', 10), "
                + "(4, 1, 'ANDERS', 'INGEDIEND', 10)");

        jdbc.execute((ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V2026.12.02.09.18__vast_aantal_bezoekers_kleine_ceremonie.sql"));
            return null;
        });

        assertThat(jdbc.queryForList("SELECT aantal_bezoekers FROM huwelijksdossiers ORDER BY id", Integer.class))
                .containsExactly(4, 5, 10, 10);
    }
}
