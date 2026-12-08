package nl.rotterdam.verbonden.core.features.dossier_audit.application;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditDetails;
import nl.rotterdam.verbonden.core.features.dossier_audit.domain.HashKetenControle;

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
     * Rekent de hash-keten van het hele auditlog na. Een regel die buiten de applicatie om is gewijzigd of
     * verwijderd, breekt de keten. Wie ook de hashes van alle latere regels opnieuw berekent, valt alleen op door
     * de {@link HashKetenControle#laatsteHash()} van een eerdere controle te vergelijken met de keten van nu.
     */
    HashKetenControle controleerHashKeten();
}
