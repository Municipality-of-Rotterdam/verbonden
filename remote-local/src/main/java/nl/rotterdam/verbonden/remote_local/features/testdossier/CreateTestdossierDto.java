package nl.rotterdam.verbonden.remote_local.features.testdossier;

/**
 * @param huwelijkstypeId    de ceremonie
 * @param status             hoe ver het dossier is ingevuld
 * @param internationaleAkte met een internationale akte kost ook een gratis ceremonie geld
 */
public record CreateTestdossierDto(long huwelijkstypeId, TestdossierStatus status, boolean internationaleAkte) {
}
