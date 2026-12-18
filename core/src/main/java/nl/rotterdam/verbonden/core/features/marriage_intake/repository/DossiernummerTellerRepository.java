package nl.rotterdam.verbonden.core.features.marriage_intake.repository;

import jakarta.persistence.LockModeType;
import nl.rotterdam.verbonden.core.persistence.DossiernummerTellerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface DossiernummerTellerRepository extends JpaRepository<DossiernummerTellerEntity, String> {

    /**
     * Maakt de teller van een maand aan als die er nog niet is. Twee dossiers die tegelijk de eerste van een maand
     * zijn, maken zo niet allebei een teller aan.
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO dossiernummer_tellers (jaar_maand, laatste_volgnummer)
            VALUES (:jaarMaand, 0)
            ON CONFLICT (jaar_maand) DO NOTHING
            """)
    void maakAanAlsNieuw(@Param("jaarMaand") String jaarMaand);

    /**
     * De teller met een lock, zodat gelijktijdige dossiers op elkaar wachten en elk een eigen volgnummer krijgen.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM DossiernummerTellerEntity t WHERE t.jaarMaand = :jaarMaand")
    DossiernummerTellerEntity findForUpdate(@Param("jaarMaand") String jaarMaand);
}
