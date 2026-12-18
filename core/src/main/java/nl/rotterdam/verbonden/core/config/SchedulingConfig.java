package nl.rotterdam.verbonden.core.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Zet het uitvoeren van {@code @Scheduled}-methoden aan, bijvoorbeeld het verzenden van e-mails die in de wacht staan
 * en het opvragen van de uitslag van betalingen die daar lang op wachten.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
