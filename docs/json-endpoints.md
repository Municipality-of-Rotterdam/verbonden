# JSON-endpoints voor dossiers

Verbonden heeft twee JSON-endpoints in de beheeromgeving. Ze zijn bedoeld voor
**RPA (robotic process automation) en virtuele assistenten**: software die namens een medewerker dossiers ophaalt
en verwerkt, bijvoorbeeld om gegevens over te nemen in een ander systeem.

| Endpoint | Inhoud |
|----------|--------|
| `GET /beheer/dossiers/json` | Lijst van alle dossiers met UUID, dossiernummer, aanmaakmoment, indieningsmoment en status, nieuwste eerst |
| `GET /beheer/dossiers/{dossierId}/json` | Alle gegevens van één dossier |

De paden zijn relatief aan het context path van de applicatie; lokaal is dat `/verbonden`
(`http://localhost:8080/verbonden/beheer/dossiers/json`).

Een gebruikelijke werkwijze: haal eerst de lijst op, kies de dossiers die verwerkt moeten worden (bijvoorbeeld op
status of indieningsmoment) en haal daarna per dossier de details op.

## Toegang

Beide endpoints vallen onder dezelfde autorisatie als de dossierpagina's in de beheeromgeving.

- De aanroeper moet ingelogd zijn als medewerker. Zonder geldige sessie volgt een redirect naar `/login`.
- Toegestane rollen: `BEHEER`, `SUPERUSER`, `KEYUSER`, `WERKVERDELER`, `PLANNER` en `MEDEWERKER`. Andere rollen,
  zoals `BABS`, krijgen `403 Forbidden`.

Een RPA-proces of virtuele assistent logt dus in met een eigen medewerkeraccount met een van deze rollen. Dat
gebeurt op dezelfde manier als een medewerker inlogt, en daarna gebruikt het proces de sessie van die login.

## Lijst van dossiers

`GET /beheer/dossiers/json`

Geeft een JSON-array met alle dossiers, nieuwste eerst (gesorteerd op `aangemaaktOp`). De lijst bevat geen
persoonsgegevens en raadpleegt de BRP niet. Opvragen wordt daarom niet in het inzagelog vastgelegd.

```json
[ {
  "dossierId" : "a8e4d7c2-1b3f-4e5a-8c9d-0f1e2d3c4b5a",
  "dossiernummer" : "vb-2026-nov-15",
  "aangemaaktOp" : "2026-11-21T14:02:31",
  "ingediendOp" : "2026-11-28T09:44:12",
  "status" : "INGEDIEND"
}, {
  "dossierId" : "3f1c2b9e-8a7d-4c1e-9b2a-1d5e6f7a8b9c",
  "dossiernummer" : "vb-2026-nov-14",
  "aangemaaktOp" : "2026-11-20T10:15:00",
  "ingediendOp" : null,
  "status" : "CONCEPT"
} ]
```

| Veld | Type | Betekenis |
|------|------|-----------|
| `dossierId` | UUID | Identificatie van het dossier; te gebruiken in het detail-endpoint |
| `dossiernummer` | tekst | Leesbaar nummer van het dossier, zoals `vb-2027-jan-12`. Een geïmporteerd dossier heeft het nummer uit het systeem waar het vandaan komt |
| `aangemaaktOp` | datum-tijd | Moment waarop het dossier is aangemaakt |
| `ingediendOp` | datum-tijd of `null` | Moment waarop de aanvraag is ingediend; `null` zolang het dossier niet is ingediend |
| `status` | tekst | `CONCEPT`, `INGEDIEND`, `TOEGEWEZEN`, `IN_BEHANDELING`, `WACHT_OP_AANVULLING`, `WACHT_OP_BETALING`, `WACHT_OP_CEREMONIE`, `AKTE_PASSEREN`, `AKTE_GEPASSEERD` of `GEANNULEERD` |

Het kanaal van een dossier (in het detail-endpoint) is `ONLINE`, `BALIE`, `VIDEO` of `IMPORT`.

## Eén dossier

`GET /beheer/dossiers/{dossierId}/json`

Geeft alle gegevens van één dossier als JSON-object. Naast de velden uit de lijst zijn dat onder meer:

- het kanaal waarlangs het dossier is aangemaakt, en door wie;
- de ceremonie: registratietype, huwelijkstype, ceremoniesoort, taal, aantal bezoekers, locatie (ook een vrij
  gekozen locatie) en datum en tijd;
- de partners en de getuigen;
- de gekozen extra's en de prijzen;
- de bestanden, betalingen en betaalmutaties;
- of het dossier compleet is.

Omdat dit endpoint persoonsgegevens bevat, wordt elke opvraging in het inzagelog vastgelegd, op naam van het
ingelogde account. Net als wanneer een medewerker het dossier in de beheeromgeving bekijkt.

Is `{dossierId}` geen geldige UUID, of bestaat het dossier niet, dan volgt `404 Not Found`.

## Formaat

- `Content-Type: application/json`, tekenset UTF-8.
- Datums en tijden staan in ISO 8601, als lokale tijd zonder tijdzone (`2026-11-28T09:44:12`, of `1990-04-01` voor
  een datum).
- Waarden met een eigen type, zoals een BSN, postcode of bedrag, staan als hun waarde in de JSON (`"bsn" :
  "999990007"`) en niet als genest object.
- De responses worden niet gecachet.
