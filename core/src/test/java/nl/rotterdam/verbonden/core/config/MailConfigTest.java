package nl.rotterdam.verbonden.core.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MailConfigTest {

    @Test
    void zonderVerplichteInstellingen_noemtDeFoutmeldingZeAllemaal() {
        MailConfig config = new MailConfig();

        assertThatThrownBy(config::controleerVerplichteInstellingen)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("verbonden.mail.wijzigen-url")
                .hasMessageContaining("verbonden.mail.wijzigen-voorwaarden")
                .hasMessageContaining("verbonden.mail.getuigen-url")
                .hasMessageContaining("verbonden.mail.telefoonnummer");
    }

    @Test
    void legeInstelling_geldtAlsOntbrekend() {
        MailConfig config = volledig();
        config.setTelefoonnummer(" ");

        assertThatThrownBy(config::controleerVerplichteInstellingen)
                .hasMessageEndingWith(": verbonden.mail.telefoonnummer");
    }

    @Test
    void metAlleVerplichteInstellingen_isGoed() {
        assertThatCode(volledig()::controleerVerplichteInstellingen).doesNotThrowAnyException();
    }

    private static MailConfig volledig() {
        MailConfig config = new MailConfig();
        config.setWijzigenUrl("https://example.org/wijzigen");
        config.setWijzigenVoorwaarden("Aanpassen kan 3 dagen gratis.");
        config.setGetuigenUrl("https://example.org/getuigen");
        config.setTelefoonnummer("14 000");
        return config;
    }
}
