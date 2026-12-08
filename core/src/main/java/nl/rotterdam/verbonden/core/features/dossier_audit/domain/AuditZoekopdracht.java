package nl.rotterdam.verbonden.core.features.dossier_audit.domain;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Waarop het auditlog wordt doorzocht. Elk criterium is optioneel; zonder criteria levert het alle regels op.
 *
 * @param dossierId  alleen regels over dit dossier
 * @param medewerker alleen regels van deze medewerker (de gebruikersnaam, precies)
 * @param van        alleen regels vanaf deze dag
 * @param tot        alleen regels tot en met deze dag
 */
public record AuditZoekopdracht(UUID dossierId, String medewerker, LocalDate van, LocalDate tot)
        implements Serializable {

    public AuditZoekopdracht {
        medewerker = medewerker == null || medewerker.isBlank() ? null : medewerker.strip();
    }

    public static AuditZoekopdracht alles() {
        return new AuditZoekopdracht(null, null, null, null);
    }
}
