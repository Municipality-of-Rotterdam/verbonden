ALTER TABLE huwelijksdossiers
    DROP CONSTRAINT huwelijksdossiers_status_check;

ALTER TABLE huwelijksdossiers
    ALTER COLUMN status TYPE VARCHAR(30),
    ADD COLUMN behandelaar VARCHAR(255);

CREATE TABLE dossier_status (
    id BIGSERIAL PRIMARY KEY,
    dossier_id BIGINT NOT NULL REFERENCES huwelijksdossiers(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL,
    medewerker VARCHAR(255) NOT NULL,
    gewijzigd_op TIMESTAMP NOT NULL,
    behandelaar VARCHAR(255)
);

CREATE INDEX dossier_status_dossier_idx ON dossier_status (dossier_id, id);
CREATE INDEX huwelijksdossiers_behandelaar_idx ON huwelijksdossiers (behandelaar);

-- Geaccepteerd wordt Ingediend: de behandeling begint opnieuw met toewijzen. Afgewezen wordt Geannuleerd.
UPDATE huwelijksdossiers
SET status = CASE
    WHEN status = 'CONCEPT' THEN 'CONCEPT'
    WHEN status IN ('GEANNULEERD', 'AFGEWEZEN') THEN 'GEANNULEERD'
    ELSE 'INGEDIEND'
END;

ALTER TABLE huwelijksdossiers
    ADD CONSTRAINT huwelijksdossiers_status_check
        CHECK (status IN ('CONCEPT', 'INGEDIEND', 'TOEGEWEZEN', 'IN_BEHANDELING',
                          'WACHT_OP_AANVULLING', 'WACHT_OP_BETALING', 'WACHT_OP_CEREMONIE',
                          'AKTE_PASSEREN', 'AKTE_GEPASSEERD', 'GEANNULEERD'));
