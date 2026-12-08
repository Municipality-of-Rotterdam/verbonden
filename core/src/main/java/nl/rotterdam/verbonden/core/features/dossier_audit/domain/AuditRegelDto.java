package nl.rotterdam.verbonden.core.features.dossier_audit.domain;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Eén regel uit het auditlog, voor de rol AUDIT.
 *
 * @param dossierId {@code null} bij het gebruik van het auditlog zelf
 * @param details   de details als JSON; {@code null} als de actie geen details heeft
 */
public record AuditRegelDto(long id, LocalDateTime tijdstip, String medewerker, AuditActie actie, UUID dossierId,
                            String details, String hash) implements Serializable {
}
