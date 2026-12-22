# Codeconventies

Lees het deel dat bij je wijziging hoort, bij het schrijven én bij het reviewen. Mechanische regels staan hier niet: die bewaken `CodeConventiesTest` (thema en basispagina, formulieren als private inner class, geen `serialVersionUID`, primitieven in service- en repository-interfaces, lijsten als projectie in plaats van entities), `EntityConventiesTest` en `MigratieNamenTest`. `./mvnw verify` draait ze, ook in CI.

## Service layer
- JPA Entities mogen de service layer niet verlaten.
- De inputs en outputs van de service layer moeten altijd immutable `record` klassen zijn (DTOs, commands en resultaatobjecten).
- Service implementaties mogen intern JPA Entities gebruiken, maar mogen ze **nooit** teruggeven aan of ontvangen van de presentation layer.
- Annoteer alle lees-methoden in een `@Service`-implementatie met `@Transactional(readOnly = true)` en schrijf-/verwijdermethoden met `@Transactional`, zodat de Hibernate-sessie open blijft voor lazy-loaded collecties.
- Splits de DTO's altijd op naar gebruik: gebruik `CreateXxxDto` voor aanmaken (geen id, geen aangemaaktOp), `ChangeXxxDto` voor wijzigen (met id, zonder aangemaaktOp), en `ListXxxDto` voor weergave/overzichten (uitsluitend de velden die in de lijstweergave worden getoond — niet alle entiteitsvelden). Dit zijn aparte `record`-klassen; dupliceer velden gerust.
- **Beheer-service methode conventies:**
    - `create`-methoden retourneren de aangemaakte primaire sleutel als primitief (`long`, niet `Long`).
    - `update`-methoden retourneren `void`.
    - `delete`- en toggle-methoden accepteren de primaire sleutel als primitief (`long id`, niet `Long id`).
- Een lijst haal je altijd op met een `@Query` die met `SELECT new ...` direct op een DTO of projectie-record mapt en alleen de kolommen selecteert die nodig zijn, zoals `LocatieRepository.findAllProjectedUnpaged()`. Haal geen entities op om ze daarna in Java om te zetten (`repository.findAll().stream().map(e -> new ListXxxDto(...))`): een entity haalt alle kolommen op, ook grote zoals bestandsinhoud, en kan bij het omzetten lazy relaties inladen. `CodeConventiesTest` keurt een repository-methode af die een lijst entities teruggeeft, en elke aanroep van de geërfde `findAll()` of `findAllById()`.
    - Een waarde die de database kan uitrekenen, reken je in de query uit: `verwijderd` uit `active` met `CASE WHEN ... END`, een aantal met `SIZE(...)`, de laatste poging met een subquery. Wat de database niet kan, zoals een tekst opsplitsen, doe je in Java op de projectie.
    - Heeft één feature een projectie nodig, zet de query dan in een repository van die feature. Die mag `org.springframework.data.repository.Repository<XxxEntity, Long>` uitbreiden en uit meerdere entities selecteren, zoals `PlanningRepository`.
    - Een entity ophalen om die te wijzigen mag wel. Een verwijzing naar een andere entity leg je met `getReferenceById(id)`, zonder die entity op te halen.
- Een lijstweergave haalt wat ze per rij nodig heeft in dezelfde query op (een join of subquery in de projectie), zodat het aantal queries gelijk blijft bij meer rijen.

## Bijwerkingen en externe systemen
Geldt voor e-mail, betalen, notificaties en elke `@Scheduled`-verwerker.
- Een bijwerking van een gebruikersactie (bijv. de bevestigingsmail bij het indienen) laat die actie altijd slagen. Vang fouten bij het voorbereiden op in de service-implementatie, log ze en leg de bijwerking vast als mislukt. Vang ze vóór de grens van een Spring-proxy: een exception die de proxy passeert, maakt de transactie van de actie rollback-only.
- Geef elke ontvanger een eigen bericht met een eigen status, zodat een afgewezen adres of een nieuwe poging bij de één de ander niet raakt.
- Een `@Scheduled`-verwerker vangt fouten per item op, zodat één fout item de rest van de batch laat doorgaan.
- Elke verbinding met een extern systeem heeft een timeout, met de standaardwaarde in core (zie `SmtpTimeoutConfig`).
- Bepaal of een fout tijdelijk of permanent is aan de hand van wat de library echt gooit: lees de Javadoc of broncode. Voorbeeld: `JavaMailSenderImpl` geeft een fout per bericht door in `MailSendException.getMessageExceptions()`, zonder cause.

## Configuratie en dependencies
- `core` is een bibliotheek zonder eigen `application.properties`. Standaardwaarden staan in core: als veldwaarde in een `@ConfigurationProperties`-klasse (zie `MailConfig`) of in een `@Configuration`-klasse. `app-local` bevat alleen lokale waarden (database, Mailpit) en dient als voorbeeld voor een productie-installatie.
- Declareer elke library die je direct importeert in de `pom.xml` van de module; een transitieve dependency kan bij een update verdwijnen.
- Laat `<version>` weg bij dependencies die Spring Boot beheert, zodat ze met de Boot-versie mee bewegen.

## Wicket
- Roep in `onInitialize()` nooit `getObject()` aan op een `LoadableDetachableModel` of een model dat daarvan afhankelijk is. Gebruik afgeleide modellen via `model.map(...)` voor componenten en zichtbaarheid, zodat data pas tijdens renderen wordt geladen en na detach bij een volgende request wordt vernieuwd.
- Injecteer altijd een service **interface** (niet de implementatie) via `@SpringBean`, zodat Wicket een JDK dynamic proxy kan aanmaken (voorkomt CGLIB-/Objenesis-problemen zonder no-arg constructor).
- **`RdFormFieldTextInput` met een niet-`String` modeltype:** wanneer het HTML-inputtype een custom Java-type vereist (bijv. `setHtmlInputType("time")` → `LocalTime`, `setHtmlInputType("date")` → `LocalDate`, `setHtmlInputType("number")` → `Integer`/`BigDecimal`), roep dan altijd `setModelType(Xxx.class)` aan zodat Wicket het type correct kan converteren bij formulier-submit. Voorbeeld: `.setHtmlInputType("time").setModelType(LocalTime.class)`.
- **Geen method references naar geërfde methoden in geserialiseerde componenten:** schrijf `(CeremonieTaal t) -> t.name()`, niet `CeremonieTaal::name`. Twee zulke references in dezelfde klasse (bijv. `RegistratieType::name` en `CeremonieTaal::name`, beide `Enum.name()`) zijn na serialisatie van de pagina niet meer te onderscheiden. Wicket bewaart pagina's geserialiseerd, dus dan krijgt de ene keuzelijst de renderer van de andere en volgt een `ClassCastException`. In WicketTester zie je dit niet, want die serialiseert niet.
- Gebruik voor formulieren een **`FormDto`** klasse (mutable POJO, implementeert `Serializable`) als model object van het `Form`. Maak een `Model<FormDto> model = Model.of(formDto)` aan en gebruik dat als model van het `Form` én als eerste argument voor `LambdaModel.of(model, f -> f.veld, (f, v) -> f.veld = v)` voor elk veld. Gebruik `ListModel` voor `List`-velden (`Model.of(new ArrayList<>())` werkt niet betrouwbaar voor lijsten in Wicket).
- **Formulieren worden OO opgebouwd via een inner class** die `Form<XxxFormDto>` uitbreidt. Gebruik nooit een anonieme klasse of een formulier dat in een variabele wordt gestopt. De inner class:
    - Is `private` en heet `CreateXxxForm` (aanmaken) of `ChangeXxxForm` (wijzigen).
    - Bevat een `onInitialize()`-methode die alle kinderen toevoegt via **één** varargs `add()`-aanroep, zodat de hiërarchie van het formulier direct zichtbaar is in de code.
    - Bevat een `onSubmit()`-methode voor de submit-logica.
    - Heeft toegang tot de `@SpringBean`-service van de omringende page (via de outer class reference).
    - Voorbeeld: `private class CreateBabsForm extends Form<BabsFormDto> { ... }` (in `BabsCreatePage`)
- **FormDto-conventies:**
    - Velden zijn `private` met standaard getters en setters. Gebruik voor `LambdaModel`-bindingen **method references** in plaats van inline lambdas: `LambdaModel.of(model, BabsFormDto::getNaam, BabsFormDto::setNaam)`. In Java kunnen lambdas niet direct naar instantievelden wijzen zoals method references naar methoden kunnen wijzen; getters en setters zijn daarom noodzakelijk voor leesbare bindingen.
    - Gebruik `LocalDate` voor datumvelden (niet `String`). Wicket converteert automatisch via de globaal geregistreerde `LocalDateWicketConverter` (ISO-formaat) in `WicketApplication.newConverterLocator()`.
    - In de statische `vanDto(XxxDto dto)`-methode worden waarden via setters overgenomen: `form.setVeld(dto.veld())`. Gebruik **nooit** een null-naar-lege-string coercitie zoals `dto.veld() != null ? dto.veld() : ""`. Uitzondering: voor `List`-velden geldt een fallback naar een lege `ArrayList` (`dto.lijst() != null ? new ArrayList<>(dto.lijst()) : new ArrayList<>()`).

## Entities
- JPA Entity klassen eindigen op `Entity` (bijv. `BabsEntity`) en staan in `nl.rotterdam.verbonden.core.persistence`.
- **Niet-wijzigbare velden van een Entity gaan via de constructor, niet via setters.** Velden die na het aanmaken nooit meer wijzigen (bijv. de parent-relatie, een BSN, een volgnummer) krijgen `updatable = false` op `@Column`/`@JoinColumn`, worden gezet in een constructor met argumenten en krijgen **geen setter**. Alleen velden die mogen wijzigen krijgen een setter. `@Id`- en `@Version`-velden krijgen nooit een setter. Een Entity met zo'n constructor heeft daarnaast een `protected` no-arg constructor, uitsluitend voor JPA. Gebruik geen `final` op entity-velden (niet toegestaan door de JPA-specificatie).
    - Kinderen die bij een parent-collectie horen, worden bij voorkeur via een methode op de parent aangemaakt (bijv. `HuwelijksDossierEntity.voegPartnerToe(bsn)`), zodat de parent afleidbare waarden zoals de volgorde bepaalt en de relatie in beide richtingen consistent blijft.
    - `EntityConventiesTest` (ArchUnit) bewaakt deze regel voor alle velden met `@Id`, `@Version` of `updatable = false`.
- Voeg geen JPA-annotaties toe aan klassen buiten het `persistence`-package.

## Algemeen
- Aanmaken en wijzigen mogen nooit op dezelfde pagina staan. Gebruik altijd afzonderlijke pagina's (bijv. `BabsCreatePage` en `BabsUpdatePage`).
- Voeg alleen code toe die wordt gebruikt: elke klasse, methode, getter en returnwaarde heeft een aanroeper die hem nodig heeft.

## Database-migraties (Flyway)
- Geef een nieuwe migratie als versie het moment van aanmaken: `VYYYY.MM.DD.HH.MM__omschrijving.sql` (bijv. `V2026.11.02.14.40__create_dossier_mails.sql`). Gebruik geen volgnummer; dat botst met andere branches. Alleen V1 tot en met V44 hebben nog een volgnummer.
- Flyway draait met `outOfOrder` (zie `FlywayConfig`): een migratie met een ouder tijdstip dan de laatst uitgevoerde wordt alsnog uitgevoerd. Een migratie mag dus niet afhangen van een migratie uit een andere, nog niet gemergde branch.

## Integratietests
- Gebruik in integratietests altijd **services** om testdata aan te maken, niet repositories of JPA Entities. Entities mogen alleen binnen service-implementaties gebruikt worden.
- Gebruik `@Transactional` op de testklasse zodat elke test in een transactie draait die na afloop wordt teruggedraaid. Hierdoor is geen handmatige cleanup van testdata nodig.
- **Let op bij nested transacties:** wanneer een service-methode `@Transactional(propagation = REQUIRES_NEW)` gebruikt, commit die inner-transactie onafhankelijk en wordt **niet** teruggedraaid door de `@Transactional` op de testklasse. In dat geval moet je de data handmatig opschonen in een `@BeforeEach`-methode via service-methoden (bijv. `delete()`/`deleteAll()`), zodat de database vóór elke test weer in de oorspronkelijke staat is.
- Een test double van een library (bijv. `OpvangendeMailSender`) bootst de echte implementatie na, ook in de vorm van de exceptions: dezelfde klasse, dezelfde cause en dezelfde ingepakte fouten. Zo test de code wat hij in productie krijgt.
- Wanneer seed-data (Flyway) interfereert met de test, verwijder die data via service-methoden in een `@BeforeEach`-methode. Door `@Transactional` wordt ook deze cleanup na de test teruggedraaid.

## Datum en tijd
- Logica die afhangt van de huidige datum of tijd vraagt die op via de geïnjecteerde `java.time.Clock` (bean in `ClockConfig`): `LocalDate.now(clock)`, nooit `LocalDate.now()` zonder klok.
- Tests van datum- en tijdafhankelijke logica moeten reproduceerbaar zijn: ze mogen niet afhangen van de dag waarop ze draaien. Zet in integratietests de klok vast met `InstelbareKlok.zetOp(datum)` en zet hem terug met `zetTerug()` in een `@AfterEach` (de Spring-context wordt gedeeld tussen testklassen). Reken verwachte waarden uit vanaf die vaste datum, nooit vanaf de systeemklok.
- Test zulke logica op meerdere vaste datums met `@ParameterizedClass` of `@ParameterizedTest`: in elk geval alle zeven weekdagen, een maandovergang en een jaarovergang (zie `BeschikbareSlotsIntegrationTest`).
- Gebruik geen `if` in een test die een controle op sommige datums overslaat. Reken de verwachting zo uit dat de controle op elke datum iets test.

## Value types
- Gebruik **value types** voor domeinwaarden die validatie, type-veiligheid of semantiek toevoegen (bijv. `PersonFullName` voor een volledige naam).
- Value types implementeren de `ValueHolder<T>` interface met een `T getValue()` methode.
- `toString()` retourneert `SimpleClassName[value]`, bijvoorbeeld `PersonFullName[Jan de Vries]`. Gebruik `getValue()` wanneer de ruwe waarde nodig is (bijv. voor weergave in UI of opslag in database).
- Validatie vindt plaats in de constructor. Gooi specifieke `RuntimeException`-subklassen bij ongeldige input (bijv. `PersonFullNameTooShortException`, `PersonFullNameTooLongException`).
- **JPA-integratie:** maak een `AttributeConverter` aan in het `persistence`-package die de conversie tussen het value type en het databasetype afhandelt. Gebruik `@Convert(converter = ...)` op het entity-veld.
- **Wicket-integratie:** maak een `IConverter` aan in het `ui`-package die de conversie tussen `String` en het value type afhandelt. Vang validatie-excepties af en geef nette Wicket `ConversionException`-meldingen. Registreer de converter globaal in `WicketApplication.newConverterLocator()`.
- Value types worden gebruikt in JPA Entities, DTOs (`CreateXxxDto`, `ChangeXxxDto`, `ListXxxDto`) en `FormDto`-klassen — consistent door alle lagen heen.
- `ValueHolder<T>` staat in `nl.rotterdam.verbonden.core.domain` — een gedeeld package, niet in een feature-package — zodat meerdere features het kunnen hergebruiken.
- Concrete value types (bijv. `PersonFullName`, `Telefoonnummer`, `Emailadres`, `BurgerServiceNummer`) staan **ook** in `nl.rotterdam.verbonden.core.domain`, samen met hun exceptions: ze zijn applicatiebreed en niet aan één feature gebonden. Alleen hun `AttributeConverter` (in `persistence`) en eventuele `IConverter` (in een `ui`-package) blijven bij de laag waar ze worden gebruikt.

## Teksten
- Zet elke tekst die een gebruiker ziet, op burger- én beheerpagina's, in `core/src/main/java/nl/rotterdam/verbonden/core/WicketApplication.utf8.properties`: koppen, uitleg, knoppen, labels, foutmeldingen en validatiemeldingen. Verwijs ernaar met `<wicket:message key="...">` in de HTML of met `getString(...)`, `ResourceModel` of `StringResourceModel` in Java. Zet geen tekst vast in de HTML of in Java. Tekst die in de HTML tussen `<wicket:message>`-tags staat, is alleen voorbeeldtekst: bij het tonen vervangt Wicket die door de tekst uit het properties-bestand.
- Schrijf teksten op burgerpagina's (o.a. `marriage_intake`, `burger_common`) op **taalniveau B1**, volgens de regels in `.claude/skills/taalniveau/SKILL.md`. Dit geldt voor alle tekst die een burger ziet: koppen, uitleg, knoppen, foutmeldingen en validatiemeldingen.
- Spreek de burger aan met **u/uw**, ook als de tekst over beide partners gaat ("Plan uw dag", "U kunt", "Uw gegevens"). Gebruik nooit je/jij/jouw of jullie.
- Controleer nieuwe of gewijzigde burgerteksten met die skill voordat je ze oplevert.
- Beheerpagina's zijn voor medewerkers; daar is vaktaal toegestaan (C1). Schrijf ook daar zo eenvoudig als het kan.
