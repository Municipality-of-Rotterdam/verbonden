ALTER TABLE dossier_mails ADD COLUMN medewerker VARCHAR(255);

-- Een bijlage wordt één keer opgeslagen, ook als dezelfde e-mail naar beide partners gaat.
CREATE TABLE dossier_mail_bijlagen
(
    id           BIGSERIAL PRIMARY KEY,
    dossier_id   BIGINT       NOT NULL REFERENCES huwelijksdossiers (id) ON DELETE CASCADE,
    bestandsnaam VARCHAR(255) NOT NULL,
    content_type VARCHAR(255) NOT NULL,
    inhoud       BYTEA        NOT NULL
);

CREATE INDEX dossier_mail_bijlagen_dossier_id_idx ON dossier_mail_bijlagen (dossier_id);

CREATE TABLE dossier_mail_bijlage_koppelingen
(
    mail_id    BIGINT NOT NULL REFERENCES dossier_mails (id) ON DELETE CASCADE,
    bijlage_id BIGINT NOT NULL REFERENCES dossier_mail_bijlagen (id) ON DELETE CASCADE,
    PRIMARY KEY (mail_id, bijlage_id)
);

CREATE INDEX dossier_mail_bijlage_koppelingen_bijlage_id_idx ON dossier_mail_bijlage_koppelingen (bijlage_id);
