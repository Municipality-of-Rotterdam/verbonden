-- Meldt de betaalprovider de uitslag van een online betaling niet, en kent hij hem ook niet als Verbonden ernaar
-- vraagt, dan legt een medewerker de uitslag zelf vast. Hier staat wie dat deed; leeg als de uitslag van de
-- betaalprovider kwam.
ALTER TABLE betalingen
    ADD COLUMN uitslag_vastgelegd_door VARCHAR(255);

-- Verbonden zoekt geregeld naar betalingen die al een tijd op de uitslag wachten
CREATE INDEX betalingen_wacht_op_uitslag_idx ON betalingen (gestart_op) WHERE status = 'GESTART';
