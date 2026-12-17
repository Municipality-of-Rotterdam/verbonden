-- De beschikbaarheden van de trouwlocaties lopen tot en met 31 december 2026. Voeg voor elke beschikbaarheid die op
-- die datum eindigt een nieuwe versie toe die van 1 januari t/m 31 december 2027 geldt, met dezelfde locatie,
-- ceremoniesoort, dag, tijden, duur en prijs. De bestaande beschikbaarheden blijven ongewijzigd.
-- Bestaat er al een gelijke beschikbaarheid voor 2027, dan wordt er geen tweede aangemaakt.
INSERT INTO trouwlocaties_beschikbaarheden
    (locatie_id, ceremonie_soort, dag_van_de_week, start_tijd, eind_tijd, duur_in_minuten, prijs,
     ingangsdatum, einddatum)
SELECT b.locatie_id, b.ceremonie_soort, b.dag_van_de_week, b.start_tijd, b.eind_tijd, b.duur_in_minuten, b.prijs,
       DATE '2027-01-01', DATE '2027-12-31'
FROM trouwlocaties_beschikbaarheden b
WHERE b.einddatum = DATE '2026-12-31'
  AND NOT EXISTS (
    SELECT 1
    FROM trouwlocaties_beschikbaarheden n
    WHERE n.locatie_id = b.locatie_id
      AND n.ceremonie_soort = b.ceremonie_soort
      AND n.dag_van_de_week = b.dag_van_de_week
      AND n.start_tijd = b.start_tijd
      AND n.eind_tijd = b.eind_tijd
      AND n.ingangsdatum = DATE '2027-01-01'
      AND n.einddatum = DATE '2027-12-31'
);
