# Auditlogging

Dit document beschrijft hoe Verbonden vastlegt wat medewerkers met dossiers doen, en hoe die vastlegging te
controleren is. Het is bedoeld voor gemeenten die willen beoordelen of dit past bij hun eisen voor privacy en
informatiebeveiliging, en wat ze zelf nog moeten regelen.

## In het kort

- Elke keer dat een medewerker een dossier bekijkt, wijzigt of exporteert, komt er een regel in het
  **auditlog**. Ook verversen van de dossierpagina telt mee.
- Op de detailpagina van een dossier ziet de medewerker een **teller**: "Auditregistraties: 38". Die loopt op
  door zijn eigen handelingen. Dat herinnert hem eraan dat raadplegingen worden vastgelegd en te controleren zijn.
- Alleen de aparte rol **`AUDIT`** kan zien *wie* wat *wanneer* heeft gedaan. Die rol heeft verder geen toegang
  tot dossiers of beheer. Gewone beheerrollen krijgen geen toegang tot het auditlog.
- Ook het gebruik van het auditlog zelf (opzoeken, doorzoeken, exporteren, controleren) wordt vastgelegd.
- De regels vormen een **hash-keten**. Een regel die buiten de applicatie om is gewijzigd of verwijderd, valt op
  bij de controle.

## Wat er wordt vastgelegd

Elke regel bevat:

| Gegeven | Toelichting |
|---|---|
| Medewerker | De gebruikersnaam van de ingelogde medewerker |
| Tijdstip | Datum en tijd van de handeling |
| Actie | Bijvoorbeeld *Dossier bekeken*, *Afspraak gewijzigd*, *Dossier geëxporteerd* |
| Dossier | Het dossier-ID; leeg bij het gebruik van het auditlog zelf |
| Details | Alleen waar nodig, zie hieronder |
| Hash | De schakel in de hash-keten |

Vastgelegd worden onder meer:

- **Raadplegen:** een dossier openen of verversen, een bestand downloaden, een verstuurde e-mail bekijken.
- **Wijzigen:** dossier aanmaken, ceremonie, datum en tijd, partnergegevens, getuigen, extra's, een vrije
  trouwlocatie goedkeuren, indienen, accepteren, afwijzen, annuleren, bestanden, notities en betaalmutaties.
- **Exporteren:** de export van een dossier (JSON) en de export van de trouwlijst (één regel per dossier op de
  lijst).

De regel wordt opgeslagen in dezelfde databasetransactie als de handeling. Een handeling kan dus niet slagen
zonder regel, en een mislukte handeling laat geen regel achter.

### Dataminimalisatie

Het auditlog bevat zelf zo min mogelijk persoonsgegevens:

- Bij **persoonsgegevens** (partners, getuigen, vrije trouwlocatie) staat alleen *welk veld* is gewijzigd, niet
  de oude of nieuwe waarde.
- Bij **status, datum en tijd, ceremonie en extra's** staan wel de oude en nieuwe waarde. Die zijn nodig om een
  wijziging te kunnen beoordelen.
- Bij **bestanden, e-mails, notities en betaalmutaties** staat alleen het id.
- Bij het opzoeken van een dossier door de auditor staat de zoekterm (die een BSN kan zijn) **niet** in het log,
  alleen de gevonden dossiers.

## De teller op de detailpagina

Bovenaan de detailpagina van een dossier staat het totale aantal regels over dat dossier, met een korte
toelichting. De medewerker ziet alleen het aantal, niet wie, wanneer of wat.

- De teller wordt geteld nadat het openen is vastgelegd. De zojuist geregistreerde raadpleging telt dus mee.
- Verversen en wijzigen laten de teller oplopen.
- Het gebruik van het auditlog door de rol `AUDIT` telt niet mee: die regels horen niet bij een dossier.
- De teller staat alleen op de detailpagina, dus alleen bij dossiers die de medewerker toch al mag openen.

**Restrisico:** een medewerker die de teller eerder heeft gezien, kan bij een volgend bezoek zien dat er
tussentijds iets met het dossier is gebeurd. Wie, wat en wanneer blijft verborgen. Neem dit mee in de
privacy- en risicoanalyse.

## De rol `AUDIT`

| Functionaliteit | Andere rollen | `AUDIT` |
|---|---|---|
| Teller bij een toegankelijk dossier zien | Ja | Nee (geen toegang tot dossiers) |
| Afzonderlijke auditregels en de geschiedenis van een dossier zien | Nee | Ja |
| Auditregels exporteren (CSV) | Nee | Ja |
| Auditregels wijzigen of verwijderen | Nee | Nee |

De service controleert de rol zelf; het verbergen van schermen is niet de enige drempel. Na het inloggen komt
een gebruiker met alleen `AUDIT` direct op het auditlog (`/beheer/audit`).

Wat de auditor kan:

- **Dossier opzoeken** op BSN, buitenlands persoonsnummer of gekozen achternaam van een partner, of op het
  dossier-ID. Bijvoorbeeld bij de vraag van een burger: "Wie heeft er in ons dossier gekeken?". Met één knop
  toont hij daarna alle regels van dat dossier.
- **Auditregels zoeken** op dossier, medewerker en periode. Het scherm toont de nieuwste 500 regels; de
  CSV-export bevat alle regels die aan de zoekopdracht voldoen.
- **De hash-keten controleren**, zie hieronder.

## Hash-keten

Elke regel bevat een SHA-256-hash over zijn eigen inhoud en de hash van de regel ervoor. Wordt een regel buiten
de applicatie om gewijzigd of verwijderd, dan klopt de keten vanaf dat punt niet meer.

Iemand met schrijftoegang tot de database kan de hele keten wel opnieuw berekenen. Daarom werkt de controle met
een notitie buiten de applicatie:

1. De auditor opent *Hash-keten controleren* en controleert de keten.
2. Klopt de keten, dan toont het scherm de **laatste hash**. De auditor noteert die buiten Verbonden,
   bijvoorbeeld in het controleverslag. Klopt de keten niet, dan toont het scherm geen hash: eerst moet worden
   uitgezocht wat er is gebeurd, en de hash van de vorige controle blijft het vergelijkingspunt.
3. Bij de volgende controle vult de auditor de genoteerde hash in. Staat die niet meer in de keten, dan is het
   log mogelijk opnieuw opgebouwd.

Regels van vóór de invoering van de hash-keten hebben geen hash; de keten begint bij de eerste nieuwe regel.

## Wat Verbonden niet afdwingt

- **Databasetoegang:** iemand met schrijftoegang tot de database kan het auditlog wijzigen. Verbonden maakt dat
  aantoonbaar (hash-keten met genoteerde hash), maar voorkomt het niet. Beperk wie die toegang heeft.
- **Bewaartermijn:** het auditlog wordt nog niet automatisch opgeschoond. Stel vast hoe lang het bewaard moet
  worden. De bewaartermijn moet minstens zo lang zijn als die van de dossiers zelf.

## Wat de gemeente zelf regelt

- **Wie de rol `AUDIT` krijgt:** alleen medewerkers die vanuit hun functie bevoegd zijn om te controleren. Maak
  er een aparte groep voor in de identity provider.
- **Een controleproces:** bijvoorbeeld periodieke steekproeven, onderzoek naar ongebruikelijk veel raadplegingen
  en onderzoek naar aanleiding van vragen of klachten. De preventieve werking van de teller hangt mede af van de
  wetenschap dat er echt wordt gecontroleerd.
- **Privacy- en risicoanalyse (DPIA):** inclusief het restrisico van de teller.
- **Medezeggenschap:** het vastleggen van wat medewerkers doen kan instemming van de ondernemingsraad vereisen.
- **Communicatie aan medewerkers:** dat hun handelingen worden vastgelegd en dat er wordt gecontroleerd.
