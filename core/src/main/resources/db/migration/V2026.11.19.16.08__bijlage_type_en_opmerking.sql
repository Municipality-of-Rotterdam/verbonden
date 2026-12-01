ALTER TABLE dossier_bestanden
    ADD COLUMN bijlage_type VARCHAR(50) NOT NULL DEFAULT 'OVERIGE',
    ADD COLUMN opmerking VARCHAR(255);

ALTER TABLE dossier_bestanden
    ALTER COLUMN bijlage_type DROP DEFAULT;
