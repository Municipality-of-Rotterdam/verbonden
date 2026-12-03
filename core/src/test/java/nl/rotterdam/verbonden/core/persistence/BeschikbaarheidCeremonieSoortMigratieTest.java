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
class BeschikbaarheidCeremonieSoortMigratieTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void bestaandeBeschikbaarheidKrijgtDeBijpassendeCeremonieSoort() {
        jdbc.execute("CREATE TEMP TABLE trouwlocaties_beschikbaarheden "
                + "(id BIGINT PRIMARY KEY, huwelijkstype VARCHAR(20) NOT NULL) ON COMMIT DROP");
        jdbc.update("INSERT INTO trouwlocaties_beschikbaarheden (id, huwelijkstype) "
                + "VALUES (1, 'REGULIER'), (2, 'GRATIS'), (3, 'EENVOUDIG')");

        jdbc.execute((ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource(
                    "db/migration/V2026.12.03.11.32__beschikbaarheid_ceremonie_soort.sql"));
            return null;
        });

        assertThat(jdbc.queryForList("SELECT ceremonie_soort FROM trouwlocaties_beschikbaarheden ORDER BY id",
                String.class))
                .containsExactly("GROOT", "KLEIN", "MIDDELGROOT");
    }
}
