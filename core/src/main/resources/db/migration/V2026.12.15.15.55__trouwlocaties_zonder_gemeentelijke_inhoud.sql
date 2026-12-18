-- De omschrijvingen, foto's en informatielinks die V2026.12.03.16.02 bij de trouwlocaties zette, horen bij één
-- gemeente. Een gemeente zet die in een eigen migratie; lokale voorbeelddata staat in app-local (db/sampledata).
-- Alleen waarden die nog precies zo zijn als V2026.12.03.16.02 ze zette, gaan weg: wat een medewerker in beheer
-- heeft aangepast, blijft staan. De lange omschrijvingen worden vergeleken op hun md5.

UPDATE trouwlocaties
SET foto_url = NULL
WHERE foto_url IN ('/trouwlocaties/burgerzaal.webp',
                   '/trouwlocaties/felicitatiezaal.webp',
                   '/trouwlocaties/trouwzaal1.webp',
                   '/trouwlocaties/trouwzaal2.webp');

UPDATE trouwlocaties
SET detail_url = NULL
WHERE detail_url IN ('https://www.rotterdam.nl/trouwen/burgerzaal',
                     'https://www.rotterdam.nl/trouwlocatie-en-ceremonie');

UPDATE trouwlocaties
SET omschrijving = NULL
WHERE NOT vrije_locatie
  AND md5(omschrijving) IN ('0d914dd64d5b96cc827b0cca19c46806',
                            '3ecde465f5d26218f9b5c2ad82a0f263',
                            'c14e5da012cc8bb940a204b43089421c');

-- De vrije locatie krijgt weer de algemene omschrijving uit V2026.12.03.16.01.
UPDATE trouwlocaties
SET omschrijving = 'De ceremonie vindt plaats op een locatie die u zelf kiest. De locatiegegevens worden per dossier vastgelegd.'
WHERE vrije_locatie
  AND md5(omschrijving) = '6673084d4ab96bae06e60e9f2c7cbf88';
