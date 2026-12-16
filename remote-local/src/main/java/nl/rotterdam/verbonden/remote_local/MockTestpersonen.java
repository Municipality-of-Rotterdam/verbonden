package nl.rotterdam.verbonden.remote_local;

import nl.rotterdam.verbonden.core.domain.BurgerServiceNummer;
import nl.rotterdam.verbonden.core.identity.PersonInfo;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Een vaste reeks verzonnen personen in de mock-BRP, voor testdossiers. Er zijn er genoeg om na tientallen
 * testdossiers nog vrije partners te hebben. De BSN's beginnen met 9999 en voldoen aan de elfproef.
 */
public final class MockTestpersonen {

    private static final List<String> VOORNAMEN = List.of(
            "Anna", "Bram", "Carmen", "Daan", "Eva", "Finn", "Gina", "Hamza", "Iris", "Jesse",
            "Kim", "Lucas", "Maria", "Noah", "Olga", "Pim", "Rosa", "Sem", "Tess", "Yusuf");

    private static final List<String> ACHTERNAMEN = List.of(
            "Testpersoon", "Proefmans", "Voorbeeld", "Oefening", "Probeer",
            "Steekproef", "Testbeeld", "Monster", "Schets", "Ontwerp");

    private static final int EERSTE_KANDIDAAT = 999_991_000;

    private static final Map<String, PersonInfo> PERSONEN = maakPersonen();

    private MockTestpersonen() {
    }

    /** Alle testpersonen op BSN, in vaste volgorde. */
    public static Map<String, PersonInfo> personen() {
        return PERSONEN;
    }

    private static Map<String, PersonInfo> maakPersonen() {
        int aantal = VOORNAMEN.size() * ACHTERNAMEN.size();
        Map<String, PersonInfo> personen = new LinkedHashMap<>();
        int kandidaat = EERSTE_KANDIDAAT;
        while (personen.size() < aantal) {
            String bsn = Integer.toString(kandidaat++);
            if (voldoetAanElfproef(bsn)) {
                int i = personen.size();
                String voornaam = VOORNAMEN.get(i % VOORNAMEN.size());
                String achternaam = ACHTERNAMEN.get(i / VOORNAMEN.size());
                personen.put(new BurgerServiceNummer(bsn).getValue(), new PersonInfo(achternaam, voornaam,
                        voornaam.charAt(0) + ". " + achternaam, LocalDate.of(1970 + i % 30, 1 + i % 12, 1 + i % 28),
                        "Utrecht", "Nederlandse", "Ongehuwd"));
            }
        }
        return Collections.unmodifiableMap(personen);
    }

    private static boolean voldoetAanElfproef(String bsn) {
        int som = 0;
        for (int i = 0; i < 9; i++) {
            int gewicht = i == 8 ? -1 : 9 - i;
            som += gewicht * Character.getNumericValue(bsn.charAt(i));
        }
        return som % 11 == 0;
    }
}
