-- De migratie stopt zonder gegevensverlies als voor een bestaande ceremoniesoort geen huwelijkstype bestaat.
-- Herstel in dat geval eerst het ontbrekende huwelijkstype en voer de migratie opnieuw uit.
ALTER TABLE huwelijksdossiers ADD COLUMN huwelijkstype_id BIGINT;

UPDATE huwelijksdossiers d
SET huwelijkstype_id = h.id
FROM huwelijkstypen h
WHERE h.soort = d.ceremonie_soort;

ALTER TABLE huwelijksdossiers
    ALTER COLUMN huwelijkstype_id SET NOT NULL,
    ADD CONSTRAINT fk_huwelijksdossiers_huwelijkstype
        FOREIGN KEY (huwelijkstype_id) REFERENCES huwelijkstypen(id);

ALTER TABLE huwelijksdossiers DROP COLUMN ceremonie_soort;
