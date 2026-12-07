ALTER TABLE huwelijksdossiers
    DROP CONSTRAINT huwelijksdossiers_status_check;

ALTER TABLE huwelijksdossiers
    ALTER COLUMN status TYPE VARCHAR(30),
    ADD COLUMN workflow_status VARCHAR(30) NOT NULL DEFAULT 'NIEUW',
    ADD COLUMN behandelaar VARCHAR(255),
    ADD COLUMN workflow_versie BIGINT NOT NULL DEFAULT 0;

UPDATE huwelijksdossiers
SET workflow_status = 'GEANNULEERD'
WHERE status = 'GEANNULEERD';

ALTER TABLE huwelijksdossiers
    ADD CONSTRAINT huwelijksdossiers_workflow_status_check
        CHECK (workflow_status IN ('NIEUW', 'TOEGEWEZEN', 'IN_BEHANDELING', 'WACHT_OP_AANVULLING',
                                   'WACHT_OP_BETALING', 'WACHT_OP_CEREMONIE', 'AKTE_PASSEREN',
                                   'AKTE_GEPASSEERD', 'GEANNULEERD'));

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

UPDATE huwelijksdossiers
SET status = CASE
    WHEN status = 'CONCEPT' THEN 'CONCEPT'
    WHEN status IN ('GEANNULEERD', 'AFGEWEZEN') THEN 'GEANNULEERD'
    WHEN workflow_status = 'NIEUW' THEN 'INGEDIEND'
    ELSE workflow_status
END;

ALTER TABLE huwelijksdossiers
    DROP CONSTRAINT huwelijksdossiers_workflow_status_check,
    DROP COLUMN workflow_status;

ALTER TABLE huwelijksdossiers
    ADD CONSTRAINT huwelijksdossiers_status_check
        CHECK (status IN ('CONCEPT', 'INGEDIEND', 'TOEGEWEZEN', 'IN_BEHANDELING',
                          'WACHT_OP_AANVULLING', 'WACHT_OP_BETALING', 'WACHT_OP_CEREMONIE',
                          'AKTE_PASSEREN', 'AKTE_GEPASSEERD', 'GEANNULEERD'));
