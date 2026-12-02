package nl.rotterdam.verbonden.core.persistence;

import jakarta.persistence.*;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.WorkflowStatus;

import java.time.LocalDateTime;

@Entity
@Table(name = "dossier_status")
public class DossierWorkflowHistorieEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dossier_id", nullable = false, updatable = false)
    private HuwelijksDossierEntity dossier;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, updatable = false)
    private WorkflowStatus status;

    @Column(name = "medewerker", nullable = false, updatable = false)
    private String medewerker;

    @Column(name = "gewijzigd_op", nullable = false, updatable = false)
    private LocalDateTime gewijzigdOp;

    @Column(name = "behandelaar", updatable = false)
    private String behandelaar;

    protected DossierWorkflowHistorieEntity() {
    }

    public DossierWorkflowHistorieEntity(HuwelijksDossierEntity dossier, WorkflowStatus status, String medewerker,
                                        LocalDateTime gewijzigdOp, String behandelaar) {
        this.dossier = dossier;
        this.status = status;
        this.medewerker = medewerker;
        this.gewijzigdOp = gewijzigdOp;
        this.behandelaar = behandelaar;
    }
}
