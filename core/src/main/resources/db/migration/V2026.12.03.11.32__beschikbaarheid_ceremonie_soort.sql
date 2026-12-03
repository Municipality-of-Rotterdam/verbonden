-- De beschikbaarheid van trouwlocaties gebruikte nog de oude namen van de ceremoniesoorten
-- (enum HuwelijksType: GRATIS/EENVOUDIG/REGULIER). Dossiers gebruiken sinds V9 CeremonieSoort
-- (KLEIN/MIDDELGROOT/GROOT); de beschikbaarheid gaat nu mee.
ALTER TABLE trouwlocaties_beschikbaarheden RENAME COLUMN huwelijkstype TO ceremonie_soort;

UPDATE trouwlocaties_beschikbaarheden
SET ceremonie_soort = CASE ceremonie_soort
    WHEN 'GRATIS' THEN 'KLEIN'
    WHEN 'EENVOUDIG' THEN 'MIDDELGROOT'
    WHEN 'REGULIER' THEN 'GROOT'
    ELSE ceremonie_soort
END;
