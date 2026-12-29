-- Een medewerker kan partner 2 toevoegen voordat de identiteit is gecontroleerd. Het dossier kan dan nog niet worden
-- ingediend.
ALTER TABLE dossier_partners
    ADD COLUMN identiteit_nog_controleren BOOLEAN NOT NULL DEFAULT FALSE;

-- Voorkomt een derde partner als een medewerker en de partner zelf tegelijk partner 2 toevoegen
ALTER TABLE dossier_partners
    ADD CONSTRAINT dossier_partners_dossier_volgorde_uniek UNIQUE (dossier_id, volgorde);
