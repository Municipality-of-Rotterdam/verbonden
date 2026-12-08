package nl.rotterdam.verbonden.core.features.dossier_audit.repository;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;

import java.time.LocalDateTime;
import java.util.UUID;

/** Eén regel uit het auditlog, zoals nodig om de hash-keten te controleren. */
public record AuditKetenRegel(long id, UUID dossierUuid, String medewerker, AuditActie actie,
                              LocalDateTime tijdstip, String details, String hash) {
}
