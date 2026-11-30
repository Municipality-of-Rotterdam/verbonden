# Copilot Instructions

## Architectuurregels

### Packagestructuur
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

### Service layer
- JPA Entities mogen de service layer niet verlaten.
- De inputs en outputs van de service layer moeten altijd immutable `record` klassen zijn (DTOs, commands en resultaatobjecten).
- Service implementaties mogen intern JPA Entities gebruiken, maar mogen ze **nooit** teruggeven aan of ontvangen van de presentation layer.
- Annoteer alle lees-methoden in een `@Service`-implementatie met `@Transactional(readOnly = true)` en schrijf-/verwijdermethoden met `@Transactional`, zodat de Hibernate-sessie open blijft voor lazy-loaded collecties.
- Splits de DTO's altijd op naar gebruik: gebruik `CreateXxxDto` voor aanmaken (geen id, geen aangemaaktOp), `ChangeXxxDto` voor wijzigen (met id, zonder aangemaaktOp), en `ListXxxDto` voor weergave/overzichten (uitsluitend de velden die in de lijstweergave worden getoond — niet alle entiteitsvelden). Dit zijn aparte `record`-klassen; dupliceer velden gerust.
- **Beheer-service methode conventies:**
    - `create`-methoden retourneren de aangemaakte primaire sleutel als primitief (`long`, niet `Long`).
    - `update`-methoden retourneren `void`.
    - `delete`- en toggle-methoden accepteren de primaire sleutel als primitief (`long id`, niet `Long id`).
    - **Gebruik altijd primitieven** (`long`, `int`, `boolean`, …) in plaats van wrapper-typen (`Long`, `Integer`, `Boolean`, …) waar dat mogelijk is — dit geldt voor methode-parameters én retourtypen in services én repositories.
- Repository-methoden die een lijst teruggeven, geven nooit Entity-klassen terug maar DTO's of projecties (bijv. via een JPQL `SELECT new ...`-constructor-expressie). Een Entity haalt meer data op dan nodig is en kan bij het omzetten naar een DTO lazy relaties inladen.
- Een lijstweergave haalt wat ze per rij nodig heeft in dezelfde query op (`@EntityGraph` of `join fetch` op de repository-methode), zodat het aantal queries gelijk blijft bij meer rijen.

### Bijwerkingen en externe systemen
Geldt voor e-mail, betalen, notificaties en elke `@Scheduled`-verwerker.
- Een bijwerking van een gebruikersactie (bijv. de bevestigingsmail bij het indienen) laat die actie altijd slagen. Vang fouten bij het voorbereiden op in de service-implementatie, log ze en leg de bijwerking vast als mislukt. Vang ze vóór de grens van een Spring-proxy: een exception die de proxy passeert, maakt de transactie van de actie rollback-only.
- Geef elke ontvanger een eigen bericht met een eigen status, zodat een afgewezen adres of een nieuwe poging bij de één de ander niet raakt.
- Een `@Scheduled`-verwerker vangt fouten per item op, zodat één fout item de rest van de batch laat doorgaan.
- Elke verbinding met een extern systeem heeft een timeout, met de standaardwaarde in core (zie `SmtpTimeoutConfig`).
- Bepaal of een fout tijdelijk of permanent is aan de hand van wat de library echt gooit: lees de Javadoc of broncode. Voorbeeld: `JavaMailSenderImpl` geeft een fout per bericht door in `MailSendException.getMessageExceptions()`, zonder cause.

### Configuratie en dependencies
- `core` is een bibliotheek zonder eigen `application.properties`. Standaardwaarden staan in core: als veldwaarde in een `@ConfigurationProperties`-klasse (zie `MailConfig`) of in een `@Configuration`-klasse. `app-local` bevat alleen lokale waarden (database, Mailpit) en dient als voorbeeld voor een productie-installatie.
- Declareer elke library die je direct importeert in de `pom.xml` van de module; een transitieve dependency kan bij een update verdwijnen.
- Laat `<version>` weg bij dependencies die Spring Boot beheert, zodat ze met de Boot-versie mee bewegen.

### Wicket
- Roep in `onInitialize()` nooit `getObject()` aan op een `LoadableDetachableModel` of een model dat daarvan afhankelijk is. Gebruik afgeleide modellen via `model.map(...)` voor componenten en zichtbaarheid, zodat data pas tijdens renderen wordt geladen en na detach bij een volgende request wordt vernieuwd.
- Injecteer altijd een service **interface** (niet de implementatie) via `@SpringBean`, zodat Wicket een JDK dynamic proxy kan aanmaken (voorkomt CGLIB-/Objenesis-problemen zonder no-arg constructor).
- Het Rotterdam NLDS-thema wordt op één plek geactiveerd: `VerbondenBasePage` zet `NldsRotterdamDesignSystemThemeBehavior.INSTANCE` op de `RdRootTransparentContainer` van `<html>`. Zet het thema of de thema-class (`rods-theme`) nooit zelf in markup of in een subklasse. Zodra een tweede gemeente aansluit, komt de keuze voor het thema uit de configuratie.
- **`RdFormFieldTextInput` met een niet-`String` modeltype:** wanneer het HTML-inputtype een custom Java-type vereist (bijv. `setHtmlInputType("time")` → `LocalTime`, `setHtmlInputType("date")` → `LocalDate`, `setHtmlInputType("number")` → `Integer`/`BigDecimal`), roep dan altijd `setModelType(Xxx.class)` aan zodat Wicket het type correct kan converteren bij formulier-submit. Voorbeeld: `.setHtmlInputType("time").setModelType(LocalTime.class)`.
- Gebruik voor formulieren een **`FormDto`** klasse (mutable POJO, implementeert `Serializable`) als model object van het `Form`. Maak een `Model<FormDto> model = Model.of(formDto)` aan en gebruik dat als model van het `Form` én als eerste argument voor `LambdaModel.of(model, f -> f.veld, (f, v) -> f.veld = v)` voor elk veld. Gebruik `ListModel` voor `List`-velden (`Model.of(new ArrayList<>())` werkt niet betrouwbaar voor lijsten in Wicket).
- **Formulieren worden OO opgebouwd via een inner class** die `Form<XxxFormDto>` uitbreidt. Gebruik nooit een anonieme klasse of een formulier dat in een variabele wordt gestopt. De inner class:
    - Is `private` en heet `CreateXxxForm` (aanmaken) of `ChangeXxxForm` (wijzigen).
    - Bevat een `onInitialize()`-methode die alle kinderen toevoegt via **één** varargs `add()`-aanroep, zodat de hiërarchie van het formulier direct zichtbaar is in de code.
    - Bevat een `onSubmit()`-methode voor de submit-logica.
    - Heeft toegang tot de `@SpringBean`-service van de omringende page (via de outer class reference).
    - Voorbeeld: `private class ChangeBapsForm extends Form<BapsFormDto> { ... }`
- **FormDto-conventies:**
    - Velden zijn `private` met standaard getters en setters. Gebruik voor `LambdaModel`-bindingen **method references** in plaats van inline lambdas: `LambdaModel.of(model, BapsFormDto::getNaam, BapsFormDto::setNaam)`. In Java kunnen lambdas niet direct naar instantievelden wijzen zoals method references naar methoden kunnen wijzen; getters en setters zijn daarom noodzakelijk voor leesbare bindingen.
    - Gebruik `LocalDate` voor datumvelden (niet `String`). Wicket converteert automatisch via de globaal geregistreerde `LocalDateConverter(DateTimeFormatter.ISO_LOCAL_DATE)` in `WicketApplication`.
    - In de statische `vanDto(XxxDto dto)`-methode worden waarden via setters overgenomen: `form.setVeld(dto.veld())`. Gebruik **nooit** een null-naar-lege-string coercitie zoals `dto.veld() != null ? dto.veld() : ""`. Uitzondering: voor `List`-velden geldt een fallback naar een lege `ArrayList` (`dto.lijst() != null ? new ArrayList<>(dto.lijst()) : new ArrayList<>()`).

### Algemeen
- JPA Entity klassen eindigen op `Entity` (bijv. `BapsEntity`) en staan in `nl.rotterdam.verbonden.core.persistence`.
- **Niet-wijzigbare velden van een Entity gaan via de constructor, niet via setters.** Velden die na het aanmaken nooit meer wijzigen (bijv. de parent-relatie, een BSN, een volgnummer) krijgen `updatable = false` op `@Column`/`@JoinColumn`, worden gezet in een constructor met argumenten en krijgen **geen setter**. Alleen velden die mogen wijzigen krijgen een setter. `@Id`- en `@Version`-velden krijgen nooit een setter. Een Entity met zo'n constructor heeft daarnaast een `protected` no-arg constructor, uitsluitend voor JPA. Gebruik geen `final` op entity-velden (niet toegestaan door de JPA-specificatie).
    - Kinderen die bij een parent-collectie horen, worden bij voorkeur via een methode op de parent aangemaakt (bijv. `HuwelijksDossierEntity.voegPartnerToe(bsn)`), zodat de parent afleidbare waarden zoals de volgorde bepaalt en de relatie in beide richtingen consistent blijft.
    - `EntityConventiesTest` (ArchUnit) bewaakt deze regel voor alle velden met `@Id`, `@Version` of `updatable = false`.
- Voeg geen JPA-annotaties toe aan klassen buiten het `persistence`-package.
- Aanmaken en wijzigen mogen nooit op dezelfde pagina staan. Gebruik altijd afzonderlijke pagina's (bijv. `BapsCreatePage` en `BapsUpdatePage`).
- Voeg alleen code toe die wordt gebruikt: elke klasse, methode, getter en returnwaarde heeft een aanroeper die hem nodig heeft.
- Genereer **nooit** `serialVersionUID`-velden. We gebruiken Java-serialisatie niet op deze manier en willen geen achterwaartse compatibiliteit voor geserialiseerde klassen.

### Database-migraties (Flyway)
- Geef een nieuwe migratie als versie het moment van aanmaken: `VYYYY.MM.DD.HH.MM__omschrijving.sql` (bijv. `V2026.11.02.14.40__create_dossier_mails.sql`). Gebruik geen volgnummer; dat botst met andere branches. Alleen V1 tot en met V44 hebben nog een volgnummer.
- Flyway draait met `outOfOrder` (zie `FlywayConfig`): een migratie met een ouder tijdstip dan de laatst uitgevoerde wordt alsnog uitgevoerd. Een migratie mag dus niet afhangen van een migratie uit een andere, nog niet gemergde branch.
- `MigratieNamenTest` bewaakt de naamgeving.

### Integratietests
- Gebruik in integratietests altijd **services** om testdata aan te maken, niet repositories of JPA Entities. Entities mogen alleen binnen service-implementaties gebruikt worden.
- Gebruik `@Transactional` op de testklasse zodat elke test in een transactie draait die na afloop wordt teruggedraaid. Hierdoor is geen handmatige cleanup van testdata nodig.
- **Let op bij nested transacties:** wanneer een service-methode `@Transactional(propagation = REQUIRES_NEW)` gebruikt, commit die inner-transactie onafhankelijk en wordt **niet** teruggedraaid door de `@Transactional` op de testklasse. In dat geval moet je de data handmatig opschonen in een `@BeforeEach`-methode via service-methoden (bijv. `delete()`/`deleteAll()`), zodat de database vóór elke test weer in de oorspronkelijke staat is.
- Een test double van een library (bijv. `OpvangendeMailSender`) bootst de echte implementatie na, ook in de vorm van de exceptions: dezelfde klasse, dezelfde cause en dezelfde ingepakte fouten. Zo test de code wat hij in productie krijgt.
- Wanneer seed-data (Flyway) interfereert met de test, verwijder die data via service-methoden in een `@BeforeEach`-methode. Door `@Transactional` wordt ook deze cleanup na de test teruggedraaid.

### Datum en tijd
- Logica die afhangt van de huidige datum of tijd vraagt die op via de geïnjecteerde `java.time.Clock` (bean in `ClockConfig`): `LocalDate.now(clock)`, nooit `LocalDate.now()` zonder klok.
- Tests van datum- en tijdafhankelijke logica moeten reproduceerbaar zijn: ze mogen niet afhangen van de dag waarop ze draaien. Zet in integratietests de klok vast met `InstelbareKlok.zetOp(datum)` en zet hem terug met `zetTerug()` in een `@AfterEach` (de Spring-context wordt gedeeld tussen testklassen). Reken verwachte waarden uit vanaf die vaste datum, nooit vanaf de systeemklok.
- Test zulke logica op meerdere vaste datums met `@ParameterizedClass` of `@ParameterizedTest`: in elk geval alle zeven weekdagen, een maandovergang en een jaarovergang (zie `BeschikbareSlotsIntegrationTest`).
- Gebruik geen `if` in een test die een controle op sommige datums overslaat. Reken de verwachting zo uit dat de controle op elke datum iets test.

### Value types
- Gebruik **value types** voor domeinwaarden die validatie, type-veiligheid of semantiek toevoegen (bijv. `PersonFullName` voor een volledige naam).
- Value types implementeren de `ValueHolder<T>` interface met een `T getValue()` methode.
- `toString()` retourneert `SimpleClassName[value]`, bijvoorbeeld `PersonFullName[Jan de Vries]`. Gebruik `getValue()` wanneer de ruwe waarde nodig is (bijv. voor weergave in UI of opslag in database).
- Validatie vindt plaats in de constructor. Gooi specifieke `RuntimeException`-subklassen bij ongeldige input (bijv. `PersonFullNameTooShortException`, `PersonFullNameTooLongException`).
- **JPA-integratie:** maak een `AttributeConverter` aan in het `persistence`-package die de conversie tussen het value type en het databasetype afhandelt. Gebruik `@Convert(converter = ...)` op het entity-veld.
- **Wicket-integratie:** maak een `IConverter` aan in het `ui`-package die de conversie tussen `String` en het value type afhandelt. Vang validatie-excepties af en geef nette Wicket `ConversionException`-meldingen. Registreer de converter globaal in `WicketApplication.newConverterLocator()`.
- Value types worden gebruikt in JPA Entities, DTOs (`CreateXxxDto`, `ChangeXxxDto`, `ListXxxDto`) en `FormDto`-klassen — consistent door alle lagen heen.
- `ValueHolder<T>` staat in `nl.rotterdam.verbonden.core.domain` — een gedeeld package, niet in een feature-package — zodat meerdere features het kunnen hergebruiken.
- Concrete value types (bijv. `PersonFullName`, `Telefoonnummer`, `Emailadres`, `BurgerServiceNummer`) staan **ook** in `nl.rotterdam.verbonden.core.domain`, samen met hun exceptions: ze zijn applicatiebreed en niet aan één feature gebonden. Alleen hun `AttributeConverter` (in `persistence`) en eventuele `IConverter` (in een `ui`-package) blijven bij de laag waar ze worden gebruikt.

### Teksten
- Schrijf teksten op burgerpagina's (o.a. `marriage_intake`, `burger_common`) op **taalniveau B1**, volgens de regels in `.claude/skills/taalniveau/SKILL.md`. Dit geldt voor alle tekst die een burger ziet: koppen, uitleg, knoppen, foutmeldingen en validatiemeldingen.
- Spreek de burger aan met **u/uw**, ook als de tekst over beide partners gaat ("Plan uw dag", "U kunt", "Uw gegevens"). Gebruik nooit je/jij/jouw of jullie.
- Controleer nieuwe of gewijzigde burgerteksten met die skill voordat je ze oplevert.
- Beheerpagina's zijn voor medewerkers; daar is vaktaal toegestaan (C1). Schrijf ook daar zo eenvoudig als het kan.
