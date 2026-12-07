package nl.rotterdam.verbonden.core.features.dossier_audit.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Verzamelt de velden die bij een wijziging anders zijn geworden. Een veld dat gelijk blijft, komt niet in het
 * auditlog.
 */
public final class AuditWijzigingen {

    private final List<AuditWijziging> wijzigingen = new ArrayList<>();

    /**
     * Legt het veld vast met de oude en de nieuwe waarde. Alleen voor gegevens die geen persoonsgegevens zijn,
     * zoals een status, datum of id.
     */
    public AuditWijzigingen metWaarden(String veld, Object oud, Object nieuw) {
        if (!Objects.equals(oud, nieuw)) {
            wijzigingen.add(new AuditWijziging(veld, Objects.toString(oud, null), Objects.toString(nieuw, null)));
        }
        return this;
    }

    /** Legt alleen vast dát het veld is gewijzigd, niet de waarden; voor persoonsgegevens. */
    public AuditWijzigingen zonderWaarden(String veld, Object oud, Object nieuw) {
        if (!Objects.equals(oud, nieuw)) {
            wijzigingen.add(new AuditWijziging(veld, null, null));
        }
        return this;
    }

    public AuditDetails details() {
        return new AuditDetails(null, wijzigingen);
    }
}
