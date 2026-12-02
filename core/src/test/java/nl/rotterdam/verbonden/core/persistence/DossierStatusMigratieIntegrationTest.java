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
    void oudeStatusEnWorkflowWordenZonderNieuweHistorieVerenigd() {
        jdbc.execute("CREATE SCHEMA status_migratie_test");
        jdbc.execute("SET LOCAL search_path TO status_migratie_test");
        jdbc.execute("""
                CREATE TABLE huwelijksdossiers (
                  id bigint PRIMARY KEY, status varchar(20) NOT NULL, workflow_status varchar(30) NOT NULL,
                  behandelaar varchar(255),
                  CONSTRAINT huwelijksdossiers_status_check CHECK (status IN ('CONCEPT','INGEDIEND','GEACCEPTEERD','AFGEWEZEN','GEANNULEERD')),
                  CONSTRAINT huwelijksdossiers_workflow_status_check CHECK (workflow_status IN
                    ('NIEUW','TOEGEWEZEN','IN_BEHANDELING','WACHT_OP_AANVULLING','WACHT_OP_BETALING',
                     'WACHT_OP_CEREMONIE','AKTE_PASSEREN','AKTE_GEPASSEERD','GEANNULEERD')))
                """);
        jdbc.execute("CREATE TABLE dossier_status (id bigint PRIMARY KEY, dossier_id bigint, status varchar(30), medewerker varchar(255))");
        List<String> oude = List.of("CONCEPT", "INGEDIEND", "GEACCEPTEERD", "AFGEWEZEN", "GEANNULEERD");
        List<String> workflow = List.of("NIEUW", "TOEGEWEZEN", "IN_BEHANDELING", "WACHT_OP_AANVULLING",
                "WACHT_OP_BETALING", "WACHT_OP_CEREMONIE", "AKTE_PASSEREN", "AKTE_GEPASSEERD", "GEANNULEERD");
        long id = 0;
        for (String status : oude) {
            for (String stap : workflow) {
                jdbc.update("INSERT INTO huwelijksdossiers VALUES (?, ?, ?, ?)", ++id, status, stap,
                        status.equals("CONCEPT") && stap.equals("TOEGEWEZEN") ? "oude-behandelaar" : null);
                jdbc.update("INSERT INTO dossier_status VALUES (?, ?, ?, ?)", id, id, stap, "medewerker-" + id);
            }
        }
        jdbc.update("INSERT INTO dossier_status VALUES (?, ?, ?, ?)", id + 1, 10, "NIEUW", "tweede registratie");
        jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V2026.12.02.16.53__verenig_dossierstatus.sql"));
            return null;
        });
        id = 0;
        for (String status : oude) {
            for (String stap : workflow) {
                id++;
                String verwacht = status.equals("AFGEWEZEN") ? "GEANNULEERD"
                        : status.equals("CONCEPT") || status.equals("GEANNULEERD") ? status
                        : stap.equals("NIEUW") ? "INGEDIEND" : stap;
                assertThat(jdbc.queryForObject("SELECT status FROM huwelijksdossiers WHERE id = ?", String.class, id))
                        .as("%s / %s", status, stap).isEqualTo(verwacht);
                var historie = jdbc.queryForMap("SELECT status, medewerker FROM dossier_status WHERE id = ?", id);
                assertThat(historie.get("status")).isEqualTo(stap.equals("NIEUW") ? "CONCEPT" : stap);
                assertThat(historie.get("medewerker")).isEqualTo("medewerker-" + id);
            }
        }
        assertThat(jdbc.queryForList("SELECT status FROM dossier_status WHERE dossier_id = 10 ORDER BY id", String.class))
                .containsExactly("CONCEPT", "CONCEPT");
        assertThat(jdbc.queryForObject("SELECT behandelaar FROM huwelijksdossiers WHERE id = 2", String.class))
                .isEqualTo("oude-behandelaar");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dossier_status", Long.class)).isEqualTo(id + 1);
    }
}
