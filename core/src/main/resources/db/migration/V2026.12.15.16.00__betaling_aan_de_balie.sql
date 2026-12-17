-- Een medewerker kan vastleggen dat het paar aan de balie heeft betaald, met een betaalbewijs. Zo'n betaling heeft
-- geen betaler-BSN en geen betalingskenmerk, maar wel de medewerker die hem vastlegde en het betaalbewijs.
ALTER TABLE betalingen
    ADD COLUMN wijze VARCHAR(20) NOT NULL DEFAULT 'ONLINE',
    ADD COLUMN vastgelegd_door VARCHAR(255),
    ADD COLUMN betaalbewijs_id BIGINT REFERENCES dossier_bestanden (id),
    ALTER COLUMN betaler_bsn DROP NOT NULL,
    ALTER COLUMN betalingskenmerk DROP NOT NULL;

ALTER TABLE betalingen
    ALTER COLUMN wijze DROP DEFAULT;

ALTER TABLE betalingen
    ADD CONSTRAINT betalingen_wijze_check
        CHECK (wijze IN ('ONLINE', 'BALIE'));

-- Een online betaling heeft een betaler en een kenmerk; een betaling aan de balie een medewerker en een betaalbewijs
ALTER TABLE betalingen
    ADD CONSTRAINT betalingen_wijze_gegevens_check
        CHECK ((wijze = 'ONLINE' AND betaler_bsn IS NOT NULL AND betalingskenmerk IS NOT NULL)
            OR (wijze = 'BALIE' AND vastgelegd_door IS NOT NULL AND betaalbewijs_id IS NOT NULL));

CREATE INDEX betalingen_betaalbewijs_id_idx ON betalingen (betaalbewijs_id);
