package nl.rotterdam.verbonden.core.persistence;

import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@VerbondenIntegrationTest
@Transactional
class DossierHuwelijkstypeMigratieTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void bestaandeDossiersKrijgenHetBijpassendeHuwelijkstype() {
        jdbc.execute("CREATE TEMP TABLE huwelijkstypen (id BIGINT PRIMARY KEY, soort VARCHAR(50) UNIQUE NOT NULL) ON COMMIT DROP");
        jdbc.execute("CREATE TEMP TABLE huwelijksdossiers (id BIGINT PRIMARY KEY, ceremonie_soort VARCHAR(50) NOT NULL) ON COMMIT DROP");
        jdbc.update("INSERT INTO huwelijkstypen (id, soort) VALUES (10, 'KLEIN'), (20, 'MIDDELGROOT'), (30, 'GROOT')");
        jdbc.update("INSERT INTO huwelijksdossiers (id, ceremonie_soort) VALUES (1, 'GROOT'), (2, 'KLEIN'), (3, 'MIDDELGROOT')");

        jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V2026.11.30.16.44__dossier_huwelijkstype.sql"));
            return null;
        });

        assertThat(jdbc.queryForList("SELECT huwelijkstype_id FROM huwelijksdossiers ORDER BY id", Long.class))
                .containsExactly(30L, 10L, 20L);
    }

    @Test
    void ontbrekendHuwelijkstypeStoptDeMigratie() {
        jdbc.execute("CREATE TEMP TABLE huwelijkstypen (id BIGINT PRIMARY KEY, soort VARCHAR(50) UNIQUE NOT NULL) ON COMMIT DROP");
        jdbc.execute("CREATE TEMP TABLE huwelijksdossiers (id BIGINT PRIMARY KEY, ceremonie_soort VARCHAR(50) NOT NULL) ON COMMIT DROP");
        jdbc.update("INSERT INTO huwelijksdossiers (id, ceremonie_soort) VALUES (1, 'KLEIN')");

        assertThatThrownBy(() -> jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V2026.11.30.16.44__dossier_huwelijkstype.sql"));
            return null;
        })).hasMessageContaining("ALTER TABLE huwelijksdossiers");
    }
}
