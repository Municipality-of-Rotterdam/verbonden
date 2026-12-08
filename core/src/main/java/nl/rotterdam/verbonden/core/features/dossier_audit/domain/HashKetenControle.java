package nl.rotterdam.verbonden.core.features.dossier_audit.domain;

/**
 * De uitkomst van het controleren van de hash-keten van het auditlog.
 *
 * @param gecontroleerd      het aantal regels met een hash dat is nagerekend
 * @param zonderHash         het aantal regels van vóór de hash-keten
 * @param laatsteHash        de hash van de laatste regel; noteer die buiten de applicatie, zodat een volgende
 *                           controle kan aantonen dat de keten sindsdien niet opnieuw is opgebouwd. {@code null} als
 *                           er nog geen regels met een hash zijn.
 * @param eersteAfwijkingId  het id van de eerste regel waar de keten niet klopt; {@code null} als de keten klopt
 */
public record HashKetenControle(long gecontroleerd, long zonderHash, String laatsteHash, Long eersteAfwijkingId) {

    public boolean klopt() {
        return eersteAfwijkingId == null;
    }
}
