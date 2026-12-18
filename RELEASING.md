# Releasen naar Maven Central

Deze repository publiceert naar Maven Central onder de `nl.rotterdam`
Sonatype-namespace, via het [Central Portal](https://central.sonatype.com/).

## Wat wordt gepubliceerd

- `nl.rotterdam.verbonden:verbonden` — de parent-POM van de reactor. Wordt
  gepubliceerd omdat `verbonden-core` en `verbonden-remote-local` hiervan
  overerven, en consumers die deze artefacten resolven ook de parent-POM
  moeten kunnen ophalen.
- `nl.rotterdam.verbonden:verbonden-core` — de gedeelde productiecode en het
  publieke SPI-contract.
- `nl.rotterdam.verbonden:verbonden-remote-local` — de mock-adapter /
  referentie-implementatie.

`verbonden-app-local` wordt **niet** gepubliceerd — dat is het uitvoerbare
lokale Spring Boot-artefact, geen library waar andere projecten van
afhankelijk zijn.

Deze repository heeft zijn eigen credentials en deelt die niet met andere
Rotterdam-repositories, ook al mogen die repositories dezelfde gedeelde
`nl.rotterdam`-namespace in Sonatype beheren.

## Hoe het is ingericht

- De root-, `core`- en `remote-local`-POM's bevatten de metadata die Central vereist (`url`, `developers`,
  `scm`).
- Het Maven-profiel `release` in de parent-POM activeert `central-publishing-maven-plugin`, `maven-gpg-plugin`,
  `maven-source-plugin` en `maven-javadoc-plugin`. Het is alleen actief met `-Prelease`, zodat de gewone
  `./mvnw verify` (ook in `.github/workflows/ci.yml`) geen GPG- of Sonatype-secrets nodig heeft.
- `app-local` heeft `maven.deploy.skip=true`. Het `release`-profiel erft wel door naar `app-local`, dus tijdens
  `-Prelease` wordt het gesigneerd en krijgt het sources- en javadoc-jars, maar de deploy-stap slaat het over.
- `.github/workflows/release.yml` is een handmatige `workflow_dispatch`-workflow (zie
  [Een release maken](#een-release-maken)). De job draait in het GitHub-environment `release`; alleen die job
  kan bij de secrets.

## Eenmalige configuratie

Deze stappen zijn al uitgevoerd. Doe ze opnieuw bij het [roteren van credentials](#credentials-roteren).

1. Genereer een GPG-sleutelpaar met een rol-/teamidentiteit (niet een
   persoonlijk account), zodat de sleutel personeelswisselingen overleeft:
   ```
   gpg --full-generate-key
   ```
   Gekozen antwoorden op de prompts:
   - **Kind of key**: `(10) ECC (sign only)` — er is alleen een signing-key
     nodig voor Maven Central, geen encryptie.
   - **Elliptic curve**: `(1) Curve 25519` (Ed25519) — de default, breed
     ondersteund door GnuPG en Sonatype's Central Portal.
   - **Validity**: `2y` — niet "does not expire" (slechte practice voor een
     sleutel die in CI-secrets leeft), maar ook niet zo kort dat rotatie
     hinderlijk wordt. Zet een reminder om de sleutel op tijd te vernieuwen;
     zie [Credentials roteren](#credentials-roteren).
   - **Real name**: `Gemeente Rotterdam - Mijnloket ontwikkelteam` (niet de
     naam van de persoon die de sleutel genereert) — consistent met de
     `<developers>`-entry in de parent-POM, en zodat de sleutel niet aan één
     teamlid gebonden is.
   - **Email**: `mijnloket_ontwikkelteam@Rotterdam.onmicrosoft.com` —
     hetzelfde teamadres als in de `<developers>`-entry.
   - **Passphrase**: gegenereerd/gekozen wachtwoord, bewaard in de
     teamwachtwoordmanager (zie stap 3).
2. Publiceer de publieke sleutel naar een keyserver die Central controleert:
   ```
   gpg --keyserver keyserver.ubuntu.com --send-keys <KEY_ID>
   ```
3. Exporteer de private key ge-armored voor de GitHub-secret:
   ```
   gpg --export-secret-keys --armor <KEY_ID> > verbonden-release-key.asc
   ```
   Bewaar de inhoud van dit bestand (en de passphrase) in de
   teamwachtwoordmanager — GitHub-secrets zijn write-only en niet meer uit te
   lezen, dus zonder eigen backup ben je de sleutel kwijt bij verlies van het
   secret of bij rotatie over 2 jaar. Verwijder het lokale bestand daarna.
4. Genereer een Central Portal user token op
   [central.sonatype.com](https://central.sonatype.com/) via
   Account → Generate User Token.
5. Controleer/vraag lidmaatschap van de `nl.rotterdam`-namespace voor die
   account.
6. Voeg de 4 secrets toe aan het environment `release` onder **Settings → Environments → release** op deze
   repository (niet als repository- of organisatiebrede secrets):
   - `GPG_PRIVATE_KEY`
   - `GPG_PASSPHRASE`
   - `MAVEN_CENTRAL_USERNAME`
   - `MAVEN_CENTRAL_PASSWORD`

## Een release maken

1. Ga naar **Actions → Release to Maven Central → Run workflow**.
2. Vul de te releasen versie in (bijv. `1.0.3-beta`) en start de workflow.
3. De workflow zal:
   - De opgegeven versie zetten in alle modules.
   - Bouwen en de volledige testsuite draaien (`mvnw verify`).
   - `verbonden`, `verbonden-core` en `verbonden-remote-local` signeren, van
     sources-/javadoc-jars voorzien en als één deployment naar Maven Central
     deployen (`mvnw -Prelease deploy`).
   - De versiebump committen en een tag `v<versie>` naar `main` pushen.
   - Automatisch doorbumpen naar de eerstvolgende patch-`-SNAPSHOT`-versie
     (bijv. `1.0.2-beta` → `1.0.3-SNAPSHOT`) en dat als aparte commit
     ("Set version to next snapshot") naar `main` pushen.

De ingevoerde versie moet het patroon `<major>.<minor>.<patch>` volgen,
optioneel gevolgd door een qualifier (bijv. `-alpha`, `-rc1`). Wijkt de versie
daarvan af, dan faalt alleen de snapshot-bump-stap (de release zelf is dan al
gepubliceerd) en moet je de versie handmatig zetten.

## Een release verifiëren

- Controleer de deploymentstatus op
  [central.sonatype.com](https://central.sonatype.com/publishing/deployments) —
  moet op `PUBLISHED` staan.
- Publieke beschikbaarheid op
  [search.maven.org](https://search.maven.org/search?q=g:nl.rotterdam.verbonden)
  kan tot ~30 minuten duren na publicatie.

## Troubleshooting

- **Validatiefout door ontbrekende metadata**: Central vereist `name`,
  `description`, `url`, `licenses`, `developers` en `scm` op elke
  gepubliceerde POM. Deze staan in de `pom.xml` van elke module.
- **Ontbrekende sources-/javadoc-jar**: `maven-source-plugin` en
  `maven-javadoc-plugin` zijn geactiveerd in het `release`-profiel van de
  parent-POM (`pom.xml`); `core` en `remote-local` erven dat.
- **Signeerfout**: controleer of de secrets `GPG_PRIVATE_KEY` en
  `GPG_PASSPHRASE` nog kloppen en of de sleutel niet verlopen is.
- **Push van de release-commit/tag mislukt na publicatie**: de workflow
  probeert de push 3x met een fetch + rebase ertussen (bijv. bij een
  gelijktijdige merge naar `main`). Faalt dat alsnog, dan is het artefact
  al gepubliceerd op Central maar staan de versiebump-commit en de tag
  `v<versie>` alleen nog lokaal op de runner. Herstel handmatig: haal de
  workflow-logs erbij voor de exacte commit-inhoud (of herhaal lokaal de
  versiebump met `versions-maven-plugin:set -DnewVersion=<versie>
  -DprocessAllModules`), commit, tag met `v<versie>`, en push beide naar
  `main`.
- **Push van de snapshot-bump-commit mislukt**: zelfde retry-mechanisme (3x
  fetch + rebase) als bij de release-commit. Faalt dat alsnog, dan is de
  release zelf al geslaagd; zet de volgende `-SNAPSHOT`-versie handmatig met
  `versions-maven-plugin:set -DnewVersion=<versie>-SNAPSHOT
  -DprocessAllModules`, commit ("Set version to next snapshot") en push naar
  `main`.
- **Ingevoerde versie matcht niet `<major>.<minor>.<patch>[-qualifier]`**: de
  stap "Compute next snapshot version" kan dan geen volgende snapshotversie
  berekenen en faalt met een duidelijke foutmelding. De release zelf is op
  dat moment al gepubliceerd en getagd; zet de volgende `-SNAPSHOT`-versie
  handmatig (zie vorige punt).

## Credentials roteren

Roteer de GPG-sleutel en/of het Sonatype-token in elk van deze gevallen:

- Een teamlid dat toegang had tot de secrets verlaat het team.
- Vermoeden van compromittering (bijv. een secret per ongeluk gelekt in logs,
  een fork, of een issue/PR).
- Een GPG-sleutel nadert zijn verloopdatum.
- Periodiek volgens het beveiligingsbeleid van het team (indien van
  toepassing).

Rotatie kan zonder downtime: bestaande gepubliceerde artefacten blijven
geldig ondertekend met de oude sleutel; alleen *nieuwe* releases gebruiken de
nieuwe sleutel/het nieuwe token.

### GPG-sleutel roteren

1. Genereer een nieuw sleutelpaar (zie stap 1 hierboven).
2. Publiceer de nieuwe publieke sleutel naar een keyserver (zie stap 2).
3. Exporteer de nieuwe private key en overschrijf de secrets
   `GPG_PRIVATE_KEY` en `GPG_PASSPHRASE` in het environment `release`.
4. Doe een test-release om te bevestigen dat signeren met de nieuwe sleutel
   werkt.
5. Bij compromittering: roep de oude sleutel in met een revocation
   certificate en publiceer die revocatie naar dezelfde keyserver(s):
   ```
   gpg --output revoke.asc --gen-revoke <OUD_KEY_ID>
   gpg --keyserver keyserver.ubuntu.com --send-keys <OUD_KEY_ID>
   ```
   (Zonder compromittering hoeft de oude sleutel niet ingetrokken te worden —
   laten verlopen volgens de gekozen expiry is voldoende.)
6. Verwijder de oude private key lokaal/uit wachtwoordmanagers zodra de
   rotatie bevestigd is.

### Sonatype/Central Portal-token roteren

1. Log in op [central.sonatype.com](https://central.sonatype.com/) met de
   account die dit repository beheert.
2. Genereer een nieuw user token (Account → Generate User Token). Dit
   vervangt eventuele bestaande tokens voor die account.
3. Overschrijf de secrets `MAVEN_CENTRAL_USERNAME` en
   `MAVEN_CENTRAL_PASSWORD` in het environment `release` met het nieuwe
   token.
4. Doe een test-release om te bevestigen dat authenticatie werkt.
5. Het oude token is na het genereren van een nieuw token al ongeldig
   (Sonatype staat doorgaans één actief token per account toe) — er is geen
   aparte intrekkingsstap nodig, maar controleer dit in de accountinstellingen.

### Na elke rotatie

- Werk dit document niet bij met de daadwerkelijke sleutel-ID's/tokens (die
  horen nergens in git), maar noteer eventueel wel de rotatiedatum en reden
  in de wachtwoordmanager/het logboek van het team, niet in deze repository.
- Zorg dat de rotatie **niet gelijktijdig** gebeurt met een release-dispatch,
  om te voorkomen dat een release halverwege met verlopen credentials
  faalt.
