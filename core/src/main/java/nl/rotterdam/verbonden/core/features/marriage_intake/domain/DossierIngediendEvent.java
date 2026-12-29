package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import java.util.UUID;

/**
 * Een dossier is ingediend. Wordt gepubliceerd binnen de transactie waarin het dossier de status
 * {@link DossierStatus#INGEDIEND} krijgt.
 *
 * @param bevestigingsmail of het paar een bevestigingsmail krijgt
 */
public record DossierIngediendEvent(UUID dossierId, boolean bevestigingsmail) {
}
