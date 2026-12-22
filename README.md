# Verbonden

Verbonden is een webapplicatie waarmee burgers hun voorgenomen huwelijk of geregistreerd partnerschap
digitaal regelen, met een beheeromgeving voor de medewerkers van de gemeente.

## Features

- Digitale aangifte van een voorgenomen huwelijk of geregistreerd partnerschap door burgers (inloggen met DigiD)
- Online betalen bij het indienen, en van latere wijzigingen (betaalmutaties); betalen aan de balie vastleggen
- Beheer van dossiers: behandelstatussen, toewijzen aan een behandelaar, notities, bestanden en e-mail aan de
  partners
- Trouwlijst
- Import van dossiers uit een ander systeem
- Beheer van trouwambtenaren (BABS), trouwlocaties en beschikbaarheid, huwelijkstypen en trouwboekjes
- JSON-endpoints voor RPA en virtuele assistenten

## Ontwikkelstatus

Versie 1.0 is in acceptatie: de releases hebben de status **beta**. De functionaliteit wordt actief
doorontwikkeld. Zie [publiccode.yml](publiccode.yml) voor de projectmetadata.

## Documentatie

- [Applicatie-architectuur](docs/applicatie-architectuur.md)
- [Koppelingen met externe voorzieningen](docs/beoogde-koppelingen.md)
- [Online betalen](docs/online-betalen.md)
- [JSON-endpoints voor dossiers (RPA en virtuele assistenten)](docs/json-endpoints.md)
- [Codeconventies](CODING_STANDARDS.md)
- [Releasen naar Maven Central](RELEASING.md)

## Modules

Deze repository is een Maven-reactor met drie modules:

- **`core`** — gedeelde productiecode en de publieke SPI-contracten waarop een gemeente haar eigen voorzieningen
  aansluit: package `identity` (DigiD-login en persoonsgegevens) en package `online_betalen` (betaalprovider).
  Niet zelfstandig start-baar.
- **`remote-local`** — mock-implementaties van die SPI's (mock-DigiD-inlogpagina, mock-persoonsgegevens,
  mock-betaalprovider) voor lokale ontwikkeling.
- **`app-local`** — het uitvoerbare Spring Boot-artefact van deze repository,
  draait altijd op `core` + `remote-local`.

`core` en `remote-local` worden op Maven Central gepubliceerd (zie [RELEASING.md](RELEASING.md)), zodat een
productie-adapter (echte DigiD-OIDC, persoonsgegevens-API's en betaalprovider) in een eigen, besloten repository
tegen `verbonden-core` kan bouwen zonder deze code te forken.

## Vereisten

| Tool | Minimale versie |
|------|----------------|
| Java | 25 |
| Maven | meegeleverd via `./mvnw` |
| Docker | 24+ (voor de database en Mailpit) |

## Lokaal opstarten

### 1. Start de database

De applicatie gebruikt PostgreSQL. Start de database met Docker Compose:

```bash
docker compose up -d
```

Op Windows met Podman start `podrun.ps1` dezelfde database en Mailpit.

De database draait dan op **poort 5433** (niet de standaard 5432, om conflicten met
een eventuele lokale PostgreSQL-installatie te vermijden).

| Parameter | Waarde |
|-----------|--------|
| Host | `localhost` |
| Poort | `5433` |
| Database | `verbonden` |
| Gebruiker (eigenaar, voor Flyway) | `verbonden_owner` |
| Wachtwoord | `verbonden_owner` |
| Gebruiker (applicatie, alleen DML) | `verbonden_app` |
| Wachtwoord | `verbonden_app` |

De applicatiegebruiker wordt bij de eerste start aangemaakt door `docker/postgres/init-app-user.sql`.

Dezelfde Compose-opzet start ook **Mailpit**, een lokale mailserver die alle e-mail opvangt
(bijvoorbeeld de bevestigingsmail na het indienen van een aanvraag). SMTP draait op poort `1025`;
de ontvangen e-mails bekijkt u op <http://localhost:8025>.

De mailserver en de afzender stelt u in met `spring.mail.*` en `verbonden.mail.*` in
`app-local/src/main/resources/application.properties`. Daar staan ook de instellingen voor het opnieuw
proberen als verzenden mislukt. De SMTP-timeouts staan standaard op 10 seconden (`SmtpTimeoutConfig`). Elke
partner krijgt een eigen e-mail. E-mails worden met inhoud, ontvanger en elke verzendpoging bij het dossier
vastgelegd en zijn in het dossierbeheer te bekijken. De HTML-templates staan in
`core/src/main/resources/mail-templates`.

Medewerkers met de rol medewerker, beheer, superuser of keyuser kunnen op het tabblad Communicatie
ook zelf een e-mail aan de partners opstellen. Alleen de partners ontvangen die e-mail. Het bericht komt
in dezelfde verzendwachtrij; de verzendstatus en de medewerker zijn in het dossier te zien. De ondertekening,
het antwoordadres en de grootte die bijlagen samen mogen hebben (standaard 15 MB) stelt u in met
`verbonden.mail.ondertekening`, `verbonden.mail.antwoord-adres` en `verbonden.mail.max-bijlagen-grootte`
(zie `MailConfig`).

De bevestigingsmail na het indienen noemt de pagina om keuzes aan te passen of te annuleren
(`verbonden.mail.wijzigen-url`, met de voorwaarden uit `verbonden.mail.wijzigen-voorwaarden`), de pagina voor de
gegevens van de getuigen (`verbonden.mail.getuigen-url`) en het telefoonnummer voor vragen
(`verbonden.mail.telefoonnummer`). Deze instellingen zijn verplicht: ontbreekt er een, dan start de applicatie niet
en noemt de foutmelding welke instellingen ontbreken.

Stop de database later met:

```bash
docker compose down
```

Om ook de opgeslagen data te verwijderen:

```bash
docker compose down -v
```

### 2. Start de Spring Boot applicatie

Installeer eerst de modules (o.a. `core`) in je lokale Maven-repository, en start daarna alleen `app-local`:

```bash
./mvnw install -DskipTests
./mvnw spring-boot:run -pl app-local
```

Doe de eerste stap opnieuw na wijzigingen in `core` of `remote-local`; `spring-boot:run` gebruikt de geïnstalleerde
versie van die modules. (Met `-am` probeert Maven ook de parent-module te starten, en dat mislukt.)

De applicatie draait onder het context path `/verbonden` en is daarna bereikbaar op <http://localhost:8080/verbonden/>.

Draait er al een instantie op poort 8080, start dan een tweede op een andere poort:

```bash
./mvnw spring-boot:run -pl app-local -Dspring-boot.run.arguments=--server.port=8097
```

### 3. Beheerderssectie

De beheerpagina's zijn bereikbaar via <http://localhost:8080/verbonden/beheer>.
Je wordt doorgestuurd naar het inlogscherm.

Standaard inloggegevens voor lokaal gebruik (geconfigureerd in `application.properties`):

| Gebruikersnaam | Wachtwoord |
|----------------|-----------|
| `beheerder` | `rotterdam` |

Gebruikers uit `beheer.gebruikers` krijgen de rol `BEHEER`. De andere rollen (zoals `MEDEWERKER` en `BABS`) staan
in `Roles`; een productie-adapter kent die toe via de inlog van de gemeente.

Extra beheerders kun je toevoegen via de eigenschap `beheer.gebruikers` in
`app-local/src/main/resources/application.properties`:

```properties
# Formaat: gebruiker1:wachtwoord1,gebruiker2:wachtwoord2
# Gebruik in productie een {bcrypt}-hash als wachtwoord:
#   beheer.gebruikers=alice:{bcrypt}$2a$10$…
beheer.gebruikers=beheerder:rotterdam
```

### 4. Burgerpagina's

Open <http://localhost:8080/verbonden/> zonder in te loggen. Je komt dan op de mock-DigiD-pagina (`/verbonden/inloggen`, uit
`remote-local`). Kies daar een testpersoon om als burger in te loggen.

Je bent steeds als één gebruiker ingelogd. Na inloggen als beheerder geeft een burgerpagina 403 (en
andersom). Wissel van gebruiker door eerst uit te loggen via `/verbonden/uitloggen` (burger) of `/verbonden/logout` (beheer).

### Uitloggen

De Uitloggen-links op beheer- en burgerpagina's zijn verplicht in te stellen; `core` heeft
geen standaardwaarde, zodat een applicatie die ze vergeet niet opstart. Lokaal wijzen ze naar
de logout-endpoints van Spring Security. Het zijn absolute paden, dus inclusief het context path. In productie kan dit een URL zijn die de infra
afvangt, bijvoorbeeld om ook bij de OIDC-provider uit te loggen.

```properties
verbonden.logout.beheer-url=/verbonden/logout
verbonden.logout.burger-url=/verbonden/uitloggen
```

## Bouwen en testen

```bash
./mvnw verify
```

De tests gebruiken een embedded PostgreSQL 15 database
(via [embedded-database-spring-test](https://github.com/zonkyio/embedded-database-spring-test))
en vereisen geen draaiende Docker-container.

### Bekende waarschuwingen bij tests

- De `BeanPostProcessorChecker`-waarschuwing over `flywayDatabaseExtension` komt uit
  embedded-database-spring-test 2.8.0. De
  [upstream-oplossing](https://github.com/zonkyio/embedded-database-spring-test/commit/48b95b2914a48db0c3f19369ca76fa87d8a53e0f)
  maakt de betrokken bean-factorymethoden statisch; werk de dependency bij zodra een
  release met die oplossing beschikbaar is.
- Mockito's inline mock maker koppelt nu tijdens de tests een Java-agent aan de JVM.
  Een toekomstige JDK kan dit standaard weigeren. De aanbevolen oplossing is Mockito
  bij het starten van de test-JVM als `-javaagent` te laden; zie de
  [Mockito-documentatie](https://javadoc.io/doc/org.mockito/mockito-core/latest/org.mockito/org/mockito/Mockito.html#0.3)
  voor Maven-configuratie. Alternatieven zijn de subclass mock maker (zonder ondersteuning
  voor onder meer final en statische mocks) of `-XX:+EnableDynamicAgentLoading`.
  Die laatste optie staat dynamisch laden toe, maar vermijdt de afhankelijkheid daarvan niet.
  De JVM-melding over class-data sharing komt door de aangepaste bootstrap-classpath;
  `-Xshare:off` verbergt die melding maar schakelt class-data sharing uit.

## Bijdragen

Leuk dat je overweegt om bij te dragen aan dit project. Lees onze
[CONTRIBUTING.md](CONTRIBUTING.md) voor meer informatie over hoe je kunt
bijdragen.

### Gedragscode

Dit project hanteert een [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md). Door bij
te dragen aan dit project ga je akkoord met de voorwaarden hiervan.

## Security

Heb je een potentieel securityissue gevonden? Fijn dat je de moeite hebt
genomen om hier in te duiken. Hoe je op een veilige manier melding kan maken
vind je in [SECURITY.md](SECURITY.md).

## Licentie

[European Union Public Licence v. 1.2 (EUPL-1.2)](https://eupl.eu/1.2/en/)

Copyright © Gemeente Rotterdam.

## Contact

Vragen over dit project? Neem contact op via
[mijnloket_ontwikkelteam@Rotterdam.onmicrosoft.com](mailto:mijnloket_ontwikkelteam@Rotterdam.onmicrosoft.com).
Zie ook [publiccode.yml](publiccode.yml) voor de projectmetadata.
