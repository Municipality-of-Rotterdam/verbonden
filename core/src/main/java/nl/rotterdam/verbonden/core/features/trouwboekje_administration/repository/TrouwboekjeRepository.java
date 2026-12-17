package nl.rotterdam.verbonden.core.features.trouwboekje_administration.repository;

import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.ListTrouwboekjeDto;
import nl.rotterdam.verbonden.core.persistence.TrouwboekjeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrouwboekjeRepository extends JpaRepository<TrouwboekjeEntity, Long> {

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.ListTrouwboekjeDto(
                t.id, t.naam, t.afbeelding, t.prijs, t.startdatum, t.einddatum,
                CASE WHEN t.active = true THEN false ELSE true END)
            FROM TrouwboekjeEntity t
            ORDER BY t.naam
            """)
    List<ListTrouwboekjeDto> findAllProjected();
}
