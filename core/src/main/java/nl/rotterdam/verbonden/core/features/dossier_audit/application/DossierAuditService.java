package nl.rotterdam.verbonden.core.features.dossier_audit.application;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditDetails;

import java.util.UUID;

/**
 * Legt in het auditlog vast wat de ingelogde medewerker met een dossier doet. Roep dit aan in de transactie van de
 * handeling zelf, vóórdat de gegevens de service verlaten: mislukt het vastleggen, dan mislukt de handeling, en
 * wordt de handeling teruggedraaid, dan ook de regel in het auditlog. Roep het aan als laatste schrijvende stap:
 * vanaf dat moment houdt de transactie de hash-keten vast, en andere transacties wachten daarop.
 */
public interface DossierAuditService {

    /**
     * @throws org.springframework.transaction.IllegalTransactionStateException wanneer er geen transactie loopt
     */
    void registreer(UUID dossierId, AuditActie actie);

    /**
     * @throws org.springframework.transaction.IllegalTransactionStateException wanneer er geen transactie loopt
     */
    void registreer(UUID dossierId, AuditActie actie, AuditDetails details);

    /**
     * Het aantal regels in het auditlog over dit dossier, voor de teller op de detailpagina. Alleen het aantal: wie,
     * wanneer en wat ziet alleen de rol AUDIT. Het gebruik van het auditlog zelf telt niet mee, want die regels horen
     * niet bij een dossier.
     */
    long telRegistraties(UUID dossierId);

}
