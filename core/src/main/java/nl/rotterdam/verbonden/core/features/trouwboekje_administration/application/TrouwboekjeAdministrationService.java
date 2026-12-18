package nl.rotterdam.verbonden.core.features.trouwboekje_administration.application;

import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.ChangeTrouwboekjeDto;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.CreateTrouwboekjeDto;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.ListTrouwboekjeDto;

import java.util.List;
import java.util.Optional;

public interface TrouwboekjeAdministrationService {

    List<ListTrouwboekjeDto> findAll();

    Optional<ChangeTrouwboekjeDto> findById(long id);

    long create(CreateTrouwboekjeDto dto);

    void update(ChangeTrouwboekjeDto dto);

    /**
     * Verwijdert een trouwboekje door het inactief te maken: burgers kunnen het daarna niet meer kiezen. Het blijft in
     * het beheer staan, gemarkeerd als verwijderd, zodat het met {@link #herstel(long)} terug te zetten is.
     */
    void delete(long id);

    /**
     * Maakt een verwijderd trouwboekje weer actief, zodat burgers het binnen de start- en einddatum weer kunnen kiezen.
     */
    void herstel(long id);

    long count();
}
