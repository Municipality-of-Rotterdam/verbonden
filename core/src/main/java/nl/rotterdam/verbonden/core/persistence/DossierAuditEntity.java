package nl.rotterdam.verbonden.core.persistence;

import jakarta.persistence.*;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Eén regel in het auditlog: welke medewerker wanneer wat met een dossier heeft gedaan (inzien, wijzigen,
 * exporteren). Verwijst bewust via het UUID en niet via een relatie naar het dossier, zodat de regel blijft bestaan
 * als het dossier wordt verwijderd. Een regel wordt nooit gewijzigd; de hash maakt de regels tot een keten, zodat
 * een gewijzigde of verwijderde regel te ontdekken is.
 */
@Entity
@Table(name = "dossier_audit_log")
public class DossierAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** {@code null} bij het gebruik van het auditlog zelf (doorzoeken, exporteren, controleren). */
    @Column(name = "dossier_uuid", updatable = false)
    private UUID dossierUuid;

    @Column(name = "medewerker", nullable = false, updatable = false)
    private String medewerker;

    @Enumerated(EnumType.STRING)
    @Column(name = "actie", nullable = false, updatable = false)
    private AuditActie actie;

    @Column(name = "tijdstip", nullable = false, updatable = false)
    private LocalDateTime tijdstip;

    /** De details als JSON; {@code null} wanneer de actie geen details heeft. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "details", updatable = false)
    private String details;

    /** SHA-256 over de inhoud en de hash van de vorige regel; {@code null} bij regels van vóór de hash-keten. */
    @Column(name = "hash", updatable = false)
    private String hash;

    protected DossierAuditEntity() {
    }

    public DossierAuditEntity(UUID dossierUuid, String medewerker, AuditActie actie, LocalDateTime tijdstip,
                              String details, String hash) {
        this.dossierUuid = dossierUuid;
        this.medewerker = medewerker;
        this.actie = actie;
        this.tijdstip = tijdstip;
        this.details = details;
        this.hash = hash;
    }

    public Long getId() {
        return id;
    }

    public UUID getDossierUuid() {
        return dossierUuid;
    }

    public AuditActie getActie() {
        return actie;
    }

    public LocalDateTime getTijdstip() {
        return tijdstip;
    }

    public String getMedewerker() {
        return medewerker;
    }

    public String getDetails() {
        return details;
    }

    public String getHash() {
        return hash;
    }
}
