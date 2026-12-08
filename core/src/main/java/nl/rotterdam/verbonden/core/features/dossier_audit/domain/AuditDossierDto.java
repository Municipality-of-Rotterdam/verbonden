package nl.rotterdam.verbonden.core.features.dossier_audit.domain;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Een dossier zoals de rol AUDIT het ziet bij het opzoeken: alleen genoeg om het juiste dossier te herkennen,
 * zodat de auditor daarna kan zien wie het heeft geraadpleegd.
 */
public record AuditDossierDto(UUID dossierId, String naamPartner1, String naamPartner2, LocalDateTime aangemaaktOp,
                              String status) implements Serializable {
}
