-- Elk dossier krijgt een leesbaar dossiernummer. Nieuwe dossiers krijgen vb-<jaar>-<maand>-<volgnummer>, met een
-- volgnummer per maand van aanmaken (zie dossiernummer_tellers). Een geïmporteerd dossier houdt het nummer uit het
-- systeem waar het vandaan komt.
ALTER TABLE huwelijksdossiers
    ADD COLUMN dossiernummer VARCHAR(50);

-- Bestaande dossiers krijgen vb-2026-dec-<id>.
UPDATE huwelijksdossiers
SET dossiernummer = 'vb-2026-dec-' || id;

ALTER TABLE huwelijksdossiers
    ALTER COLUMN dossiernummer SET NOT NULL,
    ADD CONSTRAINT huwelijksdossiers_dossiernummer_uk UNIQUE (dossiernummer);

-- Het laatst uitgegeven volgnummer per maand, bijvoorbeeld 2027-01.
CREATE TABLE dossiernummer_tellers
(
    jaar_maand         VARCHAR(7) PRIMARY KEY,
    laatste_volgnummer INTEGER NOT NULL
);

-- December 2026 gaat verder na de nummers van de bestaande dossiers.
INSERT INTO dossiernummer_tellers (jaar_maand, laatste_volgnummer)
SELECT '2026-12', COALESCE(MAX(id), 0)
FROM huwelijksdossiers;

-- Een dossier uit een import heeft kanaal IMPORT.
ALTER TABLE huwelijksdossiers
    DROP CONSTRAINT huwelijksdossiers_kanaal_check,
    ADD CONSTRAINT huwelijksdossiers_kanaal_check
        CHECK (kanaal IN ('ONLINE', 'BALIE', 'VIDEO', 'IMPORT'));
