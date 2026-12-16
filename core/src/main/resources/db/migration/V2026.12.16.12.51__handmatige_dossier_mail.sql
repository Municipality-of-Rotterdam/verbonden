ALTER TABLE dossier_mails ADD COLUMN medewerker VARCHAR(255);

CREATE TABLE dossier_mail_bijlagen
(
    id           BIGSERIAL PRIMARY KEY,
    mail_id      BIGINT       NOT NULL REFERENCES dossier_mails (id) ON DELETE CASCADE,
    bestandsnaam VARCHAR(255) NOT NULL,
    content_type VARCHAR(255) NOT NULL,
    inhoud       BYTEA        NOT NULL
);

CREATE INDEX dossier_mail_bijlagen_mail_id_idx ON dossier_mail_bijlagen (mail_id);
