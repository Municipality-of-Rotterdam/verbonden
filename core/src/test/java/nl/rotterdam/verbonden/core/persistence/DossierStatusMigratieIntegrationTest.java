package nl.rotterdam.verbonden.core.persistence;

import nl.rotterdam.verbonden.core.integration_test.VerbondenIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@VerbondenIntegrationTest
@Transactional
class DossierStatusMigratieIntegrationTest {
    @Autowired private JdbcTemplate jdbc;

    @Test
    void oudeStatusWordtOmgezetEnNieuweWorkflowveldenZijnLeeg() {
        jdbc.execute("CREATE SCHEMA status_migratie_test");
        jdbc.execute("SET LOCAL search_path TO status_migratie_test");
        jdbc.execute("""
                CREATE TABLE huwelijksdossiers (
                  id bigint PRIMARY KEY, status varchar(20) NOT NULL,
                  CONSTRAINT huwelijksdossiers_status_check CHECK (status IN
                    ('CONCEPT','INGEDIEND','GEACCEPTEERD','AFGEWEZEN','GEANNULEERD')))
                """);
        List<String> oude = List.of("CONCEPT", "INGEDIEND", "GEACCEPTEERD", "AFGEWEZEN", "GEANNULEERD");
        long id = 0;
        for (String status : oude) {
            jdbc.update("INSERT INTO huwelijksdossiers VALUES (?, ?)", ++id, status);
        }

        jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V2026.12.07.16.32__dossier_workflow_en_status.sql"));
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V2026.12.09.17.55__drop_dossier_workflow_versie.sql"));
            return null;
        });

        for (String status : oude) {
            id = oude.indexOf(status) + 1L;
            String verwacht = status.equals("AFGEWEZEN") ? "GEANNULEERD"
                    : status.equals("CONCEPT") || status.equals("GEANNULEERD") ? status : "INGEDIEND";
            assertThat(jdbc.queryForObject("SELECT status FROM huwelijksdossiers WHERE id = ?", String.class, id))
                    .as("%s", status).isEqualTo(verwacht);
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dossier_status", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM huwelijksdossiers "
                + "WHERE behandelaar IS NOT NULL", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM information_schema.columns "
                + "WHERE table_schema = 'status_migratie_test' AND table_name = 'huwelijksdossiers' "
                + "AND column_name IN ('workflow_status', 'workflow_versie')", Integer.class)).isZero();
    }
}
