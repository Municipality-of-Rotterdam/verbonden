-- Notities mogen maximaal 10.000 tekens bevatten in plaats van 1.000: tools zetten er wijzigingsgeschiedenis in.
ALTER TABLE dossier_notities ALTER COLUMN tekst TYPE VARCHAR(10000);
