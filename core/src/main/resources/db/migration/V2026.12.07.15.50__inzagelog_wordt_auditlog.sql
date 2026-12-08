-- Het inzagelog wordt het auditlog: naast het inzien van een dossier legt het ook wijzigingen en exports vast.
-- De bestaande regels blijven staan; hun acties (DOSSIER_BEKEKEN, BESTAND_GEDOWNLOAD, EMAIL_BEKEKEN) bestaan nog.
ALTER TABLE dossier_inzage_log RENAME TO dossier_audit_log;
ALTER SEQUENCE dossier_inzage_log_id_seq RENAME TO dossier_audit_log_id_seq;
ALTER INDEX dossier_inzage_log_pkey RENAME TO dossier_audit_log_pkey;
ALTER INDEX dossier_inzage_log_dossier_uuid_idx RENAME TO dossier_audit_log_dossier_uuid_idx;
ALTER INDEX dossier_inzage_log_medewerker_idx RENAME TO dossier_audit_log_medewerker_idx;

-- Bij een wijziging: welke velden zijn gewijzigd en, alleen waar dat nodig is, de oude en nieuwe waarde. Bij een
-- bestand, e-mail, notitie of betaalmutatie: het id daarvan.
ALTER TABLE dossier_audit_log
    ALTER COLUMN actie TYPE VARCHAR(50),
    ADD COLUMN details JSONB;

-- Hash-keten: de SHA-256 over de inhoud van de regel en de hash van de vorige regel. Wie een regel achteraf wijzigt
-- of verwijdert, breekt de keten. Regels van vóór deze migratie hebben geen hash; de keten begint bij de eerste
-- nieuwe regel.
ALTER TABLE dossier_audit_log
    ADD COLUMN hash VARCHAR(64);
