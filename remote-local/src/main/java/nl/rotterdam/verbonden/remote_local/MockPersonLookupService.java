package nl.rotterdam.verbonden.remote_local;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.identity.PersonInfo;
import nl.rotterdam.verbonden.core.identity.PersonLookupService;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

/**
 * Mock-implementatie van {@link PersonLookupService} voor lokale ontwikkeling
 * en testen. Vervangt de daadwerkelijke Haal Centraal-koppeling (of een
 * Rotterdam-eigen alternatief) die alleen in een productie-adapter-module
 * beschikbaar is.
 */
@Component
class MockPersonLookupService implements PersonLookupService {

    private static final Map<String, PersonInfo> MOCK_PERSONEN = Map.ofEntries(
            Map.entry("999990007", new PersonInfo("Van Muiswinkel", "Erik Jan", "E.J. van Muiswinkel",
                    LocalDate.of(1984, 5, 29), "Rotterdam", "Nederlandse", "Ongehuwd")),
            Map.entry("999990019", new PersonInfo("De Vries", "Sanne Maria", "S.M. de Vries",
                    LocalDate.of(1992, 3, 14), "Den Haag", "Nederlandse", "Ongehuwd")),
            Map.entry("999990020", new PersonInfo("Jansen", "Pieter", "P. Jansen",
                    LocalDate.of(1988, 7, 22), "Groningen", "Nederlandse", "Gehuwd")),
            Map.entry("999990202", new PersonInfo("Bakker", "Willem Adriaan", "W.A. Bakker",
                    LocalDate.of(1975, 11, 3), "Assen", "Nederlandse", "Gescheiden")),
            Map.entry("999990032", new PersonInfo("Dëhlano", "Chavéliën", "C. Dëhlano",
                    LocalDate.of(2001, 6, 18), "Paramaribo", "Nederlandse", "Ongehuwd")),
            Map.entry("999990123", new PersonInfo("Hofstede", "Jan-Diederik, deIII", "J. Hofstede",
                    LocalDate.of(1999, 1, 1), "Rotterdam", "Nederlandse", "Ongehuwd")),
            Map.entry("999990135", new PersonInfo("El Amrani", "Yasmina", "Y. el Amrani",
                    LocalDate.of(1996, 2, 9), "Rotterdam", "Nederlandse", "Ongehuwd")),
            Map.entry("999990147", new PersonInfo("Öztürk", "Mehmet Can", "M.C. Öztürk",
                    LocalDate.of(1990, 8, 30), "Ankara", "Turkse", "Ongehuwd")),
            Map.entry("999990159", new PersonInfo("Van den Berg", "Lotte", "L. van den Berg",
                    LocalDate.of(1994, 12, 1), "Schiedam", "Nederlandse", "Ongehuwd")),
            Map.entry("999990160", new PersonInfo("Nguyen", "Thi Minh Anh", "T.M.A. Nguyen",
                    LocalDate.of(1993, 4, 17), "Hanoi", "Vietnamese", "Ongehuwd")),
            Map.entry("999990172", new PersonInfo("Kowalski", "Piotr", "P. Kowalski",
                    LocalDate.of(1987, 10, 5), "Gdańsk", "Poolse", "Gescheiden")),
            Map.entry("999990184", new PersonInfo("De Graaf-Smit", "Ingrid Johanna", "I.J. de Graaf-Smit",
                    LocalDate.of(1958, 6, 23), "Rotterdam", "Nederlandse", "Weduwe")),
            Map.entry("999990196", new PersonInfo("Achterberg", "Kees", "K. Achterberg",
                    LocalDate.of(2010, 3, 12), "Rotterdam", "Nederlandse", "Ongehuwd")),
            Map.entry("999990214", new PersonInfo("Santos Pereira", "Ana Beatriz", "A.B. Santos Pereira",
                    LocalDate.of(1998, 9, 27), "São Paulo", "Braziliaanse", "Ongehuwd")),
            Map.entry("999990226", new PersonInfo("Visser", "Thomas", "T. Visser",
                    LocalDate.of(1985, 1, 14), "Rotterdam", "Nederlandse", "Geregistreerd partner")),
            Map.entry("999990238", new PersonInfo("Mohamud", "Abdirahman Ali", "A.A. Mohamud",
                    LocalDate.of(1991, 7, 7), "Mogadishu", "Somalische", "Ongehuwd"))
    );

    @Override
    public Optional<PersonInfo> findByBsn(BurgerServiceNummer bsn) {
        return Optional.ofNullable(MOCK_PERSONEN.get(bsn.getValue()));
    }
}
