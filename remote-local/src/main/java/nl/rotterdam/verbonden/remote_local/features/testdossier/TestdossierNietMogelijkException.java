package nl.rotterdam.verbonden.remote_local.features.testdossier;

/** Het testdossier kan niet worden gemaakt, bijvoorbeeld omdat er geen vrij tijdslot is. */
public class TestdossierNietMogelijkException extends RuntimeException {

    public TestdossierNietMogelijkException(String message) {
        super(message);
    }
}
