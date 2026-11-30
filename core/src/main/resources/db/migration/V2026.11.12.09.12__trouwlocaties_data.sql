-- Omschrijvingen en foto's van de trouwlocaties uit V19 en van de vrije locatie uit V2026.11.12.09.10.
-- Rijen worden op naam of op de vlag vrije_locatie gevonden: de id's verschillen per database.

UPDATE trouwlocaties
SET naam         = 'Burgerzaal',
    foto_url     = '/trouwlocaties/burgerzaal.webp',
    omschrijving = '<ul>
<li>De Burgerzaal is op de eerste verdieping van het stadhuis. Er is een lift. De zaal is geschikt voor een rolstoel.</li>
<li>In de zaal is plaats voor 60 personen.</li>
<li>De ceremonie duurt 60 minuten. Binnenkomen, de ceremonie, de toespraak en de felicitaties zitten in die tijd.</li>
<li>U heeft minimaal 2 en maximaal 4 getuigen nodig.</li>
<li>U krijgt 2 parkeerkaarten. Uw gasten kunnen in de buurt parkeren. Daar moeten zij voor betalen.</li>
<li>U mag muziek meenemen en afspelen via cd, mp3 of bluetooth. De stadsorganist kan ook voor u spelen op de piano of het orgel.</li>
<li>U kiest uw top 3 trouwambtenaren van de gemeente. U kunt ook uw eigen trouwambtenaar kiezen. Kijk op de pagina Trouwambtenaar voor meer informatie.</li>
<li>De trouwambtenaar houdt een toespraak. U mag ook zelf een toespraak houden.</li>
</ul>
<p>Soms is de Burgerzaal onverwacht nodig voor iets anders. De gemeente zoekt dan samen met u een andere zaal. Zij houdt daarbij zo veel mogelijk rekening met uw wensen.</p>',
    detail_url   = 'https://www.rotterdam.nl/trouwen/burgerzaal'
WHERE naam = 'Burgerzaal';

UPDATE trouwlocaties
SET naam     = 'Felicitatiekamer',
    foto_url = '/trouwlocaties/felicitatiezaal.webp'
WHERE naam = 'Felicitatiekamer';

UPDATE trouwlocaties
SET naam         = 'Trouwzaal 1',
    foto_url     = '/trouwlocaties/trouwzaal1.webp',
    omschrijving = '<ul>
<li>De trouwzaal is op de begane grond van het stadhuis.</li>
<li>In de trouwzaal is plaats voor 70 personen.</li>
<li>De ceremonie duurt 30 minuten. Binnenkomen, de ceremonie, de toespraak en de felicitaties in de felicitatiekamer zitten in die tijd.</li>
<li>U heeft minimaal 2 en maximaal 4 getuigen nodig.</li>
<li>U krijgt 2 parkeerkaarten. Uw gasten kunnen in de buurt parkeren. Daar moeten zij voor betalen.</li>
<li>U mag muziek meenemen en afspelen via cd, mp3 of bluetooth.</li>
<li>U kiest uw top 3 trouwambtenaren van de gemeente. U kunt ook uw eigen trouwambtenaar kiezen. Kijk op de pagina Trouwambtenaar voor meer informatie.</li>
<li>De trouwambtenaar houdt een toespraak. U mag ook zelf een toespraak houden.</li>
</ul>',
    detail_url   = 'https://www.rotterdam.nl/trouwlocatie-en-ceremonie'
WHERE naam = 'Trouwzaal1';

UPDATE trouwlocaties
SET naam         = 'Trouwzaal 2',
    foto_url     = '/trouwlocaties/trouwzaal2.webp',
    omschrijving = '<ul>
<li>De trouwzaal is op de begane grond van het stadhuis.</li>
<li>In de trouwzaal is plaats voor 50 personen.</li>
<li>De ceremonie duurt 30 minuten. Binnenkomen, de ceremonie, de toespraak en de felicitaties in de felicitatiekamer zitten in die tijd.</li>
<li>U heeft minimaal 2 en maximaal 4 getuigen nodig.</li>
<li>U krijgt 2 parkeerkaarten. Uw gasten kunnen in de buurt parkeren. Daar moeten zij voor betalen.</li>
<li>U mag muziek meenemen en afspelen via cd, mp3 of bluetooth.</li>
<li>U kiest uw top 3 trouwambtenaren van de gemeente. U kunt ook uw eigen trouwambtenaar kiezen. Kijk op de pagina Trouwambtenaar voor meer informatie.</li>
<li>De trouwambtenaar houdt een toespraak. U mag ook zelf een toespraak houden.</li>
</ul>',
    detail_url   = 'https://www.rotterdam.nl/trouwlocatie-en-ceremonie'
WHERE naam = 'Trouwzaal2';

UPDATE trouwlocaties
SET naam         = 'Kies uw eigen locatie',
    omschrijving = '<p><strong>U mag ook trouwen of een partnerschap registreren op een locatie die niet van de gemeente is. Dat kan overal en op elk moment, ook in het weekend en ''s nachts. De locatie moet wel veilig zijn en voor iedereen open.</strong></p>
<ul>
<li>Uw ceremonie duurt 60 minuten.</li>
<li>Hoeveel mensen er mogen komen, verschilt per locatie.</li>
<li>U heeft minimaal 2 en maximaal 4 getuigen nodig.</li>
<li>Of u kunt parkeren, verschilt per locatie. Vraag dit na bij de locatie.</li>
<li>Of u muziek mag afspelen, verschilt per locatie.</li>
<li>U kiest uw top 3 trouwambtenaren van de gemeente. U kunt ook uw eigen trouwambtenaar kiezen. Kijk op de pagina Trouwambtenaar voor meer informatie.</li>
<li>De trouwambtenaar houdt een toespraak. U mag ook zelf een toespraak houden.</li>
</ul>
<p>Wat u aan de gemeente betaalt, hangt af van de datum en de tijd. U betaalt tussen de 770,90 en 2.168,60 euro. U ziet het bedrag als u een datum en tijd heeft gekozen. De huur van de locatie betaalt u zelf aan de locatie.</p>
<p>U heeft hiervoor een locatieverklaring nodig. Daarin verklaart de eigenaar van de locatie dat u daar mag trouwen.</p>'
WHERE vrije_locatie;
