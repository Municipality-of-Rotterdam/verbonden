# Applicatie-architectuur

Dit document beschrijft de applicatie-architectuur van `Verbonden`.

## Technische basis

- **Build-tool:** Maven-reactor (root `pom.xml`, packaging `pom`), met Spring
  Boot parent. Drie modules: `core`, `remote-local`, `app-local`.
- **Runtime:** Java 25.
- **Frameworks:** Spring Boot, Spring Data JPA, Spring Security, Apache Wicket, Flyway, PostgreSQL.
- **UI-stijl:** Rotterdam NL Design System (NLDS) componenten en thema.

## Opbouw op hoofdlijnen

De applicatielogica (in `core`) is een monoliet met duidelijke lagen:

1. **UI (Wicket pages/components)** in `features.<naam>.ui`.
2. **Applicatielaag (services)** in `features.<naam>.application`.
3. **Domeinlaag (DTOs/value types)** in `features.<naam>.domain` en `nl.rotterdam.verbonden.core.domain`.
4. **Persistentielaag** met JPA entities in `nl.rotterdam.verbonden.core.persistence` en repositories in `features.<naam>.repository`.
5. **Database**: PostgreSQL, schema/migraties via Flyway.

Belangrijke architectuurregels voor de software-structuur:

- JPA entities verlaten de servicelaag niet.
- Service I/O gebruikt immutable `record` DTOs.
- Feature-packages volgen vaste sub-packages: `ui`, `application`, `domain`, `repository`.

De volledige packagestructuur staat in [AGENTS.md](../AGENTS.md), de codeconventies in
[CODING_STANDARDS.md](../CODING_STANDARDS.md).

## Kern met koppelvlakken (SPI)

`core` bevat geen koppeling met een specifieke gemeentelijke voorziening. Een gemeente sluit die aan via de
publieke koppelvlakken in `core`:

- `identity`: de inlogpagina voor burgers (`BurgerLoginPageMount`, bijvoorbeeld DigiD), de ingelogde gebruiker
  en zijn rollen (`CurrentUserProvider`, `Roles`) en het opvragen van persoonsgegevens (`PersonLookupService`).
- `online_betalen`: de betaalprovider (`OnlineBetaalService`, `BetaalUitslagVerwerker`). Zie
  [Online betalen](online-betalen.md).

De module `remote-local` implementeert deze koppelvlakken met mocks voor lokale ontwikkeling (`mock_digid`,
`mock_betalen`, mock-persoonsgegevens). Een productie-adapter in een eigen repository implementeert ze voor de
voorzieningen van de gemeente. Zie [Koppelingen met externe voorzieningen](beoogde-koppelingen.md).

## Architectuurprincipes (Common Ground)

- **Data bij de bron:** burgergegevens worden bij de bron opgehaald (bijvoorbeeld via Haal Centraal voor adres- en oudergegevens), in plaats van langdurig te kopiëren naar Verbonden.
- **Administratief compleet maken van voorgenomen huwelijk/partnerschap:** de primaire verantwoordelijkheid van deze applicatie is het compleet maken van de aanvraag.
- **Zaakgericht vervolgproces (beoogd):** zodra een dossier administratief compleet is, wordt het doorgezet naar het zaaksysteem, waar het vervolg plaatsvindt in bestaande processen.
- **Documenten via ZGW document-API's (beoogd):** identiteitsbewijzen en andere vereiste verklaringen worden via de ZGW document-API's opgeslagen in het zaaksysteem.

## Feature-indeling

Features in `core` (package `nl.rotterdam.verbonden.core.features`):

- `marriage_intake` (burgerflow huwelijksaangifte, inclusief online betalen)
- `dossier_administration` (dossiers: details, behandelstatussen, toewijzen, notities, bestanden, betalingen)
- `dossier_mail` (e-mail aan de partners: verzendwachtrij, bevestigingsmail bij indienen en e-mail van een medewerker)
- `dossier_import` (dossiers importeren uit een ander systeem)
- `betaling_administration` (overzicht van alle betaalpogingen)
- `trouwlijst_administration` (trouwlijst)
- `babs_administration` (trouwambtenaren)
- `location_administration` (trouwlocaties en beschikbaarheid)
- `marriage_type_administration` (huwelijkstypen)
- `trouwboekje_administration` (trouwboekjes)

Nog niet gebouwd: de koppeling met het zaaksysteem en het afhandelen van taken (zoals het verwerken van
identiteitsbewijzen en verklaringen).

Daarnaast zijn er gedeelde basislagen:

- `ui` (gedeelde Wicket-hulpklassen, zoals `VerbondenBasePage`)
- `administration_common` (beheer-basispagina's)
- `burger_common` (burger-basispagina's)
- `error_common` (foutpagina's voor burger en beheer)
- `config` (Spring Boot/Wicket/Security configuratie)

## Dossierworkflow

Een dossier heeft één status. Het begint als `CONCEPT`, wordt na indienen `INGEDIEND` en kan daarna
aan een behandelaar worden toegewezen. Een concept kan ook worden geannuleerd.
`DossierWorkflowService` valideert bevoegdheden en overgangen aan de serverzijde; toewijzingen worden
atomair uitgevoerd en vereisen voor een al toegewezen dossier bevestiging van de actuele behandelaar.
Statuswijzigingen en toewijzingen worden met actor en kloktijd vastgelegd. Voor burgeracties staat als
actor `burger`, zonder BSN. De toegestane overgangen staan in `DossierStatus`.

Een dossier uit de import (kanaal `IMPORT`) krijgt de status en behandelaar uit het importbestand. De historie krijgt
één regel: die status, met de medewerker die importeerde en het moment van importeren. Van `TOEGEWEZEN` tot en met
`AKTE_PASSEREN` is een behandelaar verplicht; bij `CONCEPT` en `INGEDIEND` kan er geen zijn.

Workflowstatussen worden met rijvergrendeling gewijzigd en gecontroleerd tegen de actuele status. Gewone wijzigingen
werken alleen de gewijzigde dossierkolommen bij en schrijven de workflowstatus niet opnieuw weg. Contactgegevens van
partners hebben een eigen versiecontrole.
De trouwlijst toont dossiers met status `WACHT_OP_CEREMONIE`, `AKTE_PASSEREN` of `AKTE_GEPASSEERD`: de ceremonie staat vast.

## Diagrammen (PlantUML)

- [Context en bouwblokken](architectuur-context.puml)
- [Lagen en afhankelijkheden](architectuur-lagen.puml)

Deze diagrammen zijn in `.puml` vastgelegd zodat ze in tooling/CI te renderen zijn.
