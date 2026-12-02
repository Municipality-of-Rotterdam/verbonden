ALTER TABLE huwelijksdossiers DROP CONSTRAINT huwelijksdossiers_status_check;
ALTER TABLE huwelijksdossiers ALTER COLUMN status TYPE VARCHAR(30);

UPDATE huwelijksdossiers
SET status = CASE
    WHEN status = 'CONCEPT' THEN 'CONCEPT'
    WHEN status IN ('GEANNULEERD', 'AFGEWEZEN') THEN 'GEANNULEERD'
    WHEN workflow_status = 'NIEUW' THEN 'INGEDIEND'
    ELSE workflow_status
END;

UPDATE dossier_status SET status = 'CONCEPT' WHERE status = 'NIEUW';

ALTER TABLE huwelijksdossiers DROP CONSTRAINT huwelijksdossiers_workflow_status_check;
ALTER TABLE huwelijksdossiers DROP COLUMN workflow_status;
ALTER TABLE huwelijksdossiers ADD CONSTRAINT huwelijksdossiers_status_check
    CHECK (status IN ('CONCEPT', 'INGEDIEND', 'TOEGEWEZEN', 'IN_BEHANDELING',
                      'WACHT_OP_AANVULLING', 'WACHT_OP_BETALING', 'WACHT_OP_CEREMONIE',
                      'AKTE_PASSEREN', 'AKTE_GEPASSEERD', 'GEANNULEERD'));
