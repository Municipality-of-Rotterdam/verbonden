package nl.rotterdam.verbonden.core.persistence;

import jakarta.persistence.*;

/**
 * Een bijlage van een handmatig verstuurde e-mail. Gaat dezelfde e-mail naar meer ontvangers, dan delen die
 * e-mails één bijlage, zodat de inhoud maar één keer wordt opgeslagen.
 */
@Entity
@Table(name = "dossier_mail_bijlagen")
public class DossierMailBijlageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dossier_id", nullable = false, updatable = false)
    private HuwelijksDossierEntity dossier;

    @Column(name = "bestandsnaam", nullable = false, updatable = false)
    private String bestandsnaam;

    @Column(name = "content_type", nullable = false, updatable = false)
    private String contentType;

    @Column(name = "inhoud", nullable = false, updatable = false)
    private byte[] inhoud;

    protected DossierMailBijlageEntity() {
    }

    public DossierMailBijlageEntity(HuwelijksDossierEntity dossier, String bestandsnaam, String contentType,
                                    byte[] inhoud) {
        this.dossier = dossier;
        this.bestandsnaam = bestandsnaam;
        this.contentType = contentType;
        this.inhoud = inhoud;
    }

    public String getBestandsnaam() {
        return bestandsnaam;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getInhoud() {
        return inhoud;
    }
}
