# Agent-instructies

## Packagestructuur
De code is opgedeeld in de volgende packages:
- `nl.rotterdam.verbonden.core.persistence` — bevat uitsluitend JPA Entity klassen (geen repositories).
- `nl.rotterdam.verbonden.core.domain` — gedeelde domeininterfaces zoals `ValueHolder<T>`, die door meerdere feature-packages worden hergebruikt.
- `nl.rotterdam.verbonden.core.features.<naam>` — één package per feature (bijv. `marriage_intake` voor de aanvraag door burgers, `babs_administration` voor het beheer van BABS), opgedeeld in sub-packages (zie hieronder).
- `nl.rotterdam.verbonden.core.ui` — gedeelde Wicket-hulpklassen voor burger- en beheerpagina's, zoals `VerbondenBasePage` (thema, root, body, favicon, Bootstrap-CSS en CSP-nonce), de basis van `AdministrationBasePage` en `BurgerBasePage`.
- `nl.rotterdam.verbonden.core.administration_common` — gedeelde basisklassen voor beheerpagina's: `AdministrationBasePage` (zijbalk met navigatie).
- `nl.rotterdam.verbonden.core.burger_common` — gedeelde basisklassen voor burgerpagina's: `BurgerBasePage`.
- `nl.rotterdam.verbonden.core.error_common` — gedeelde foutafhandeling voor burger- en beheerfoutpagina's: `ServletErrorAttributes` en `VerbondenExceptionMapper` (kiest bij een `/beheer`-request de `Administration*ErrorPage` in plaats van de `Burger*ErrorPage`).
- `nl.rotterdam.verbonden.core.config` — Spring Boot configuratieklassen.
- `nl.rotterdam.verbonden.core.identity` — publiek SPI-contract (adapter-poorten zoals `PersonLookupService`, `BurgerLoginPageMount`, `AdapterPageMount`, `CurrentUserProvider`) waartegen adapter-modules zoals `remote-local` bouwen. Bewuste uitzondering op de feature-packageconventie hieronder: dit is geen feature maar een cross-cutting contract, gebruikt door meerdere features én door `WicketApplication`/`config`.
- `nl.rotterdam.verbonden.core.online_betalen` — publiek SPI-contract voor online betalen, met dezelfde uitzondering als `identity`. Uitgaand implementeert een adapter `OnlineBetaalService` (mock in `remote-local`, een echte betaalprovider in een productie-adapter). Inkomend roept de adapter `BetaalUitslagVerwerker` aan zodra de betaalprovider de uitslag meldt; core implementeert die. Het dossier wordt pas ingediend op die uitslag, nooit op wat de browser na het betalen meestuurt.

Elke feature-package bevat de volgende sub-packages:
- `feature.<naam>.ui` — Wicket-pagina's en UI-hulpklassen (FormDto, componenten).
- `feature.<naam>.application` — Service-interfaces (public) en service-implementaties (package-private).
- `feature.<naam>.domain` — DTOs en domeinklassen (`CreateXxxDto`, `ChangeXxxDto`, `ListXxxDto`, resultaatrecords).
- `feature.<naam>.repository` — Repository-interfaces.

## Codeconventies
Lees vóór je code schrijft of reviewt het deel van [`CODING_STANDARDS.md`](CODING_STANDARDS.md) dat bij je wijziging hoort: service layer, bijwerkingen en externe systemen, configuratie, Wicket, entities, Flyway-migraties, integratietests, datum en tijd, value types of teksten.

Een lijst haal je altijd op met een `@Query` die met `SELECT new ...` direct op een DTO mapt, nooit met `findAll()` of een lijst entities die je daarna in Java omzet (zie § Service layer; `CodeConventiesTest` bewaakt dit).

## Lokaal draaien
Opstarten, inloggen als beheerder of burger en van gebruiker wisselen voor een browsercheck: zie [README § Lokaal opstarten](README.md#lokaal-opstarten).
