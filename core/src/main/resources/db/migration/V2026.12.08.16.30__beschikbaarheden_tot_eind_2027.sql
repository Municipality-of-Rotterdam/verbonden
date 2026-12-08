-- De beschikbaarheden van de trouwlocaties liepen tot en met 31 december 2026. Verleng ze met een jaar, zodat er
-- ook in 2027 kan worden getrouwd. Beschikbaarheden met een andere einddatum blijven zoals ze zijn.
UPDATE trouwlocaties_beschikbaarheden
SET einddatum = DATE '2027-12-31'
WHERE einddatum = DATE '2026-12-31';
