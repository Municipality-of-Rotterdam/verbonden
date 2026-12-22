package nl.rotterdam.verbonden.core.features.dossier_import.repository;

import nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerHuwelijkstype;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerLocatie;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerTrouwboekje;
import nl.rotterdam.verbonden.core.persistence.MarriageTypeEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * De huwelijkstypen, locaties en trouwboekjes uit beheer waarnaar een importrij verwijst, ook de niet-actieve.
 */
@Repository
public interface BeheerwaardenRepository extends org.springframework.data.repository.Repository<MarriageTypeEntity, Long> {

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerHuwelijkstype(
                t.id, t.titel, t.soort, t.active)
            FROM MarriageTypeEntity t
            ORDER BY t.id
            """)
    List<BeheerHuwelijkstype> findHuwelijkstypen();

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerLocatie(
                l.id, l.naam, l.vrijeLocatie)
            FROM TrouwlocatieEntity l
            ORDER BY l.id
            """)
    List<BeheerLocatie> findLocaties();

    @Query("""
            SELECT new nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerTrouwboekje(t.id, t.naam)
            FROM TrouwboekjeEntity t
            ORDER BY t.id
            """)
    List<BeheerTrouwboekje> findTrouwboekjes();
}
