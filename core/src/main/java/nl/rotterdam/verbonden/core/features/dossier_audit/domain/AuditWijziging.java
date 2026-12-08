package nl.rotterdam.verbonden.core.features.dossier_audit.domain;

/**
 * Een gewijzigd veld. {@code oud} en {@code nieuw} zijn {@code null} bij persoonsgegevens: dan staat alleen vast
 * dát het veld is gewijzigd.
 */
public record AuditWijziging(String veld, String oud, String nieuw) {
}
