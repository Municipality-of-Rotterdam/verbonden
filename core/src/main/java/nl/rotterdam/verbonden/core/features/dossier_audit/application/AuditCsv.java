package nl.rotterdam.verbonden.core.features.dossier_audit.application;

import nl.rotterdam.verbonden.core.features.dossier_audit.domain.AuditRegelDto;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Regels uit het auditlog als CSV: puntkomma gescheiden en met een byte order mark, zodat Excel met Nederlandse
 * instellingen het bestand direct goed opent.
 */
final class AuditCsv {

    private static final String BOM = "\uFEFF";
    private static final DateTimeFormatter TIJDSTIP = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private AuditCsv() {
    }

    static byte[] van(List<AuditRegelDto> regels) {
        StringBuilder csv = new StringBuilder(BOM)
                .append(regel("id", "tijdstip", "medewerker", "actie", "dossier", "details", "hash"));
        for (AuditRegelDto r : regels) {
            csv.append(regel(String.valueOf(r.id()), TIJDSTIP.format(r.tijdstip()), r.medewerker(), r.actie().name(),
                    Objects.toString(r.dossierId(), ""), Objects.toString(r.details(), ""),
                    Objects.toString(r.hash(), "")));
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String regel(String... velden) {
        return Stream.of(velden).map(AuditCsv::veld).collect(Collectors.joining(";", "", "\r\n"));
    }

    /**
     * Tussen aanhalingstekens als dat nodig is. Een waarde die met {@code =}, {@code +}, {@code -} of {@code @}
     * begint, krijgt een apostrof ervoor: anders voert een spreadsheet hem uit als formule.
     */
    private static String veld(String waarde) {
        String veilig = !waarde.isEmpty() && "=+-@".indexOf(waarde.charAt(0)) >= 0 ? "'" + waarde : waarde;
        if (veilig.contains(";") || veilig.contains("\"") || veilig.contains("\n") || veilig.contains("\r")) {
            return "\"" + veilig.replace("\"", "\"\"") + "\"";
        }
        return veilig;
    }
}
