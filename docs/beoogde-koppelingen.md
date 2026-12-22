# Koppelingen met externe voorzieningen

Dit document beschrijft de koppelingen van Verbonden met externe voorzieningen: welke er al zijn en welke
beoogd zijn.

`core` koppelt niet rechtstreeks met de voorzieningen van een gemeente. Waar dat kan, gaat een koppeling via een
koppelvlak (SPI) in `core` dat een adapter van de gemeente implementeert. De module `remote-local` bevat mocks
van die koppelvlakken voor lokale ontwikkeling. Zie [Applicatie-architectuur](applicatie-architectuur.md).

| Koppeling | Status |
|-----------|--------|
| Inloggen met DigiD | Koppelvlak in `core` (`identity`); de echte koppeling zit in de adapter van de gemeente |
| Haal Centraal (BRP) | Koppelvlak in `core` (`PersonLookupService`); de echte koppeling zit in de adapter van de gemeente |
| Betaalprovider | Koppelvlak in `core` (`online_betalen`); de echte koppeling zit in de adapter van de gemeente |
| E-mailserver (SMTP) | Gebouwd, via de standaard Spring-instellingen (`spring.mail.*`) |
| Inloggen voor medewerkers | Lokaal met gebruikers uit `beheer.gebruikers`; een koppeling met de identity provider van de gemeente is beoogd |
| Zaaksysteem en ZGW document-API's | Beoogd |
| Virusscanner voor uploads | Beoogd |
| Berichtenbox | Beoogd |

## Inloggen met DigiD

Burgers loggen in met DigiD, via OIDC. Toegang met een Europees middel of eHerkenning wordt geweigerd. Anonieme
toegang wordt geblokkeerd.

Een DigiD-koppeling zorgt er automatisch voor dat de applicatie ook meeloopt in de periodieke DigiD-audit. Hier
zijn kosten aan verbonden.

## Haal Centraal

De applicatie koppelt met Haal Centraal om voor de met DigiD ingelogde gebruiker aanvullende gegevens op te halen, zoals:

- adresgegevens;
- ouders (voor controle op familiebanden tussen partners);
- partners (voor controle op bestaande verbintenissen).

## Betaalprovider

Het paar betaalt online bij het indienen van de aanvraag. De gemeente koppelt hiervoor haar eigen betaalprovider
via het koppelvlak `online_betalen` in `core`. Zie [Online betalen](online-betalen.md).

## E-mailserver (SMTP)

De applicatie verstuurt e-mails aan de partners: de bevestigingsmail na het indienen en e-mails die een
medewerker opstelt. Elke e-mail wordt met elke verzendpoging bij het dossier vastgelegd. Gebruik een beveiligde
verbinding met de SMTP-server. De instellingen staan in de [README](../README.md#1-start-de-database).

## Inloggen voor medewerkers

Medewerkers loggen in met hun gemeentelijke account, via een OIDC-koppeling met de identity provider van de
gemeente. De rollen van een medewerker (zie `Roles`) komen uit die inlog.

## Zaaksysteem

Voor een dossier wordt een zaak aangemaakt in het zaaksysteem van de gemeente, via de ZGW API's. Gemeenten
gebruiken verschillende zaaksystemen en API-versies; de koppeling sluit aan op de ZGW API-versie van de gemeente.
Identiteitsbewijzen en andere vereiste verklaringen worden via de ZGW document-API's in het zaaksysteem opgeslagen.

## Virusscanner voor uploads

Bestanden die worden geüpload, worden gescand op virussen.

## Berichtenbox

Communicatie naar partners kan via e-mail of via de Berichtenbox plaatsvinden.
