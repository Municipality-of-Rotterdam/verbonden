-- Het auditlog legt ook vast wie het auditlog zelf doorzoekt, exporteert of controleert. Die regels gaan niet over
-- één dossier en hebben dus geen dossier-UUID.
ALTER TABLE dossier_audit_log
    ALTER COLUMN dossier_uuid DROP NOT NULL;
