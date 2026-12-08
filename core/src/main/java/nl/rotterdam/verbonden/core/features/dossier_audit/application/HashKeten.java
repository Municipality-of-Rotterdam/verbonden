package nl.rotterdam.verbonden.core.features.dossier_audit.application;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditActie;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Berekent de hash van een regel in het auditlog: SHA-256 over de hash van de vorige regel en de inhoud van de regel,
 * samen als JSON-array. De details gaan daarin als JSON met gesorteerde velden, omdat PostgreSQL ze als JSONB opslaat
 * en daarbij de volgorde en opmaak verandert; zo levert het nalezen dezelfde hash op als het vastleggen.
 */
final class HashKeten {

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(JsonNodeFeature.WRITE_PROPERTIES_SORTED)
            .build();

    private HashKeten() {
    }

    static String hash(String vorigeHash, UUID dossierUuid, String medewerker, AuditActie actie,
                       LocalDateTime tijdstip, String details) {
        ArrayNode inhoud = JSON.createArrayNode()
                .add(vorigeHash)
                .add(dossierUuid == null ? null : dossierUuid.toString())
                .add(medewerker)
                .add(actie.name())
                .add(DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(tijdstip));
        inhoud.add(details == null ? JSON.nullNode() : JSON.readTree(details));
        return sha256(JSON.writeValueAsString(inhoud));
    }

    private static String sha256(String tekst) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(tekst.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 hoort in elke Java-runtime te zitten", e);
        }
    }
}
