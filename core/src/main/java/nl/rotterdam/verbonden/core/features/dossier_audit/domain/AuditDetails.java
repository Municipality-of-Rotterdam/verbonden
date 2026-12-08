package nl.rotterdam.verbonden.core.features.dossier_audit.domain;

import java.util.List;

/**
 * Wat er bij een actie in het auditlog hoort: het id van het bestand, de e-mail, de notitie of de betaalmutatie
 * waar de actie over gaat, of de gewijzigde velden (zie {@link AuditWijzigingen}). Bevat geen persoonsgegevens.
 */
public record AuditDetails(Long id, List<AuditWijziging> wijzigingen) {

    public AuditDetails {
        wijzigingen = wijzigingen == null ? List.of() : List.copyOf(wijzigingen);
    }

    public static AuditDetails vanId(long id) {
        return new AuditDetails(id, List.of());
    }
}
