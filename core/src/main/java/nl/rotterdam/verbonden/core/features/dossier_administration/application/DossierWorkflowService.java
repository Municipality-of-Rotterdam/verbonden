package nl.rotterdam.verbonden.core.features.dossier_administration.application;

import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface DossierWorkflowService {
    WorkflowDto findWorkflow(UUID id);
    /**
     * Eén pagina van de dossierlijst, gefilterd op kanaal en behandelaar.
     *
     * @param kanaal alleen dossiers van dit kanaal, of {@code null} voor alle kanalen
     */
    List<ListDossierDto> search(String zoekterm, AanmaakKanaal kanaal, BehandelaarFilter filter, String behandelaar,
                                Pageable pageable);

    long count(String zoekterm, AanmaakKanaal kanaal, BehandelaarFilter filter, String behandelaar);
    List<String> findBehandelaars();

    /**
     * Wijst alle dossiers atomair toe. Voor een reeds toegewezen dossier moet de bevestigde huidige
     * behandelaar exact overeenkomen met de actuele waarde; null betekent geen bevestiging.
     */
    void wijsToe(List<ToewijzingDto> opdrachten);

    /** TOEGEWEZEN kan uitsluitend via wijsToe worden bereikt. */
    void wijzigStatus(UUID id, DossierStatus status);
}
