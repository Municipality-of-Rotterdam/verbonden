package nl.rotterdam.verbonden.core.persistence;

import jakarta.persistence.*;

@Entity
@Table(name = "dossier_mail_bijlagen")
public class DossierMailBijlageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mail_id", nullable = false, updatable = false)
    private DossierMailEntity mail;

    @Column(name = "bestandsnaam", nullable = false, updatable = false)
    private String bestandsnaam;

    @Column(name = "content_type", nullable = false, updatable = false)
    private String contentType;

    @Column(name = "inhoud", nullable = false, updatable = false)
    private byte[] inhoud;

    protected DossierMailBijlageEntity() {
    }

    DossierMailBijlageEntity(DossierMailEntity mail, String bestandsnaam, String contentType, byte[] inhoud) {
        this.mail = mail;
        this.bestandsnaam = bestandsnaam;
        this.contentType = contentType;
        this.inhoud = inhoud.clone();
    }

    public String getBestandsnaam() {
        return bestandsnaam;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getInhoud() {
        return inhoud.clone();
    }
}
