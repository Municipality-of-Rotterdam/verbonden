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
class Beschikbaarheden2027MigratieTest {

    private static final String SCRIPT = "db/migration/V2026.12.10.15.00__beschikbaarheden_2027.sql";

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void beschikbaarhedenTotEind2026KrijgenEenKopieVoor2027MetDezelfdePrijs() {
        maakTabel();
        jdbc.update("""
                INSERT INTO trouwlocaties_beschikbaarheden (locatie_id, ceremonie_soort, dag_van_de_week,
                    start_tijd, eind_tijd, duur_in_minuten, prijs, ingangsdatum, einddatum) VALUES
                (10, 'KLEIN',  'MONDAY',  '09:00', '12:00', 30, 0.00,   '2026-01-01', '2026-12-31'),
                (11, 'GROOT',  'FRIDAY',  '13:00', '17:00', 60, 450.50, '2026-01-01', '2026-12-31'),
                (12, 'KLEIN',  'TUESDAY', '09:00', '12:00', 30, 0.00,   '2026-01-01', '2026-06-30'),
                (13, 'KLEIN',  'TUESDAY', '09:00', '12:00', 30, 0.00,   '2026-01-01', '2027-03-31')
                """);

        voerScriptUit();

        assertThat(jdbc.queryForList("""
                SELECT locatie_id || ' ' || ceremonie_soort || ' ' || dag_van_de_week || ' ' || start_tijd || '-'
                       || eind_tijd || ' ' || duur_in_minuten || ' ' || prijs || ' ' || ingangsdatum || ' t/m '
                       || einddatum
                FROM trouwlocaties_beschikbaarheden ORDER BY id
                """, String.class))
                .containsExactly(
                        "10 KLEIN MONDAY 09:00:00-12:00:00 30 0.00 2026-01-01 t/m 2026-12-31",
                        "11 GROOT FRIDAY 13:00:00-17:00:00 60 450.50 2026-01-01 t/m 2026-12-31",
                        "12 KLEIN TUESDAY 09:00:00-12:00:00 30 0.00 2026-01-01 t/m 2026-06-30",
                        "13 KLEIN TUESDAY 09:00:00-12:00:00 30 0.00 2026-01-01 t/m 2027-03-31",
                        "10 KLEIN MONDAY 09:00:00-12:00:00 30 0.00 2027-01-01 t/m 2027-12-31",
                        "11 GROOT FRIDAY 13:00:00-17:00:00 60 450.50 2027-01-01 t/m 2027-12-31");
    }

    @Test
    void maaktGeenTweedeKopieAlsDie2027AlBestaat() {
        maakTabel();
        jdbc.update("""
                INSERT INTO trouwlocaties_beschikbaarheden (locatie_id, ceremonie_soort, dag_van_de_week,
                    start_tijd, eind_tijd, duur_in_minuten, prijs, ingangsdatum, einddatum) VALUES
                (10, 'KLEIN', 'MONDAY', '09:00', '12:00', 30, 0.00,  '2026-01-01', '2026-12-31'),
                (10, 'KLEIN', 'MONDAY', '09:00', '12:00', 30, 25.00, '2027-01-01', '2027-12-31')
                """);

        voerScriptUit();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM trouwlocaties_beschikbaarheden", Integer.class))
                .isEqualTo(2);
    }

    private void maakTabel() {
        jdbc.execute("""
                CREATE TEMP TABLE trouwlocaties_beschikbaarheden (
                    id              BIGSERIAL PRIMARY KEY,
                    locatie_id      BIGINT NOT NULL,
                    ceremonie_soort VARCHAR(20) NOT NULL,
                    dag_van_de_week VARCHAR(20) NOT NULL,
                    start_tijd      TIME NOT NULL,
                    eind_tijd       TIME NOT NULL,
                    duur_in_minuten INT NOT NULL,
                    prijs           NUMERIC(10, 2) NOT NULL,
                    ingangsdatum    DATE NOT NULL,
                    einddatum       DATE NOT NULL
                ) ON COMMIT DROP
                """);
    }

    private void voerScriptUit() {
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource(SCRIPT));
            return null;
        });
    }
}
