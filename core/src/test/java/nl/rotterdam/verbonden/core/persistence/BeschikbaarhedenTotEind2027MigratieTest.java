package nl.rotterdam.verbonden.core.persistence;

import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@VerbondenIntegrationTest
@Transactional
class BeschikbaarhedenTotEind2027MigratieTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void alleenBeschikbaarhedenTotEind2026WordenVerlengd() {
        jdbc.execute("CREATE TEMP TABLE trouwlocaties_beschikbaarheden "
                + "(id BIGINT PRIMARY KEY, einddatum DATE NOT NULL) ON COMMIT DROP");
        jdbc.update("INSERT INTO trouwlocaties_beschikbaarheden (id, einddatum) "
                + "VALUES (1, '2026-12-31'), (2, '2026-06-30'), (3, '2027-03-31')");

        jdbc.execute((ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource(
                    "db/migration/V2026.12.08.16.30__beschikbaarheden_tot_eind_2027.sql"));
            return null;
        });

        assertThat(jdbc.queryForList("SELECT einddatum FROM trouwlocaties_beschikbaarheden ORDER BY id",
                LocalDate.class))
                .containsExactly(LocalDate.of(2027, 12, 31), LocalDate.of(2026, 6, 30), LocalDate.of(2027, 3, 31));
    }
}
