-- Sample data voor lokaal gebruik (alleen app-local): foto's en omschrijvingen bij de trouwlocaties uit core.
-- De foto's staan in static/trouwlocaties.
-- Repeatable migratie: vult alleen lege velden, zodat wijzigingen via beheer blijven staan.

UPDATE trouwlocaties AS l
SET foto_url     = COALESCE(NULLIF(l.foto_url, ''), sample.foto_url),
    omschrijving = COALESCE(NULLIF(l.omschrijving, ''), sample.omschrijving)
FROM (VALUES
          ('Burgerzaal', '/trouwlocaties/burgerzaal.webp',
           '<ul>
<li>De Burgerzaal is op de eerste verdieping. Er is een lift.</li>
<li>In de zaal is plaats voor 60 personen.</li>
<li>De ceremonie duurt 60 minuten.</li>
</ul>'),
          ('Felicitatiekamer', '/trouwlocaties/felicitatiezaal.webp', NULL),
          ('Trouwzaal 1', '/trouwlocaties/trouwzaal1.webp',
           '<ul>
<li>De trouwzaal is op de begane grond.</li>
<li>In de trouwzaal is plaats voor 70 personen.</li>
<li>De ceremonie duurt 30 minuten.</li>
</ul>'),
          ('Trouwzaal 2', '/trouwlocaties/trouwzaal2.webp',
           '<ul>
<li>De trouwzaal is op de begane grond.</li>
<li>In de trouwzaal is plaats voor 50 personen.</li>
<li>De ceremonie duurt 30 minuten.</li>
</ul>')
     ) AS sample(naam, foto_url, omschrijving)
WHERE l.naam = sample.naam;
