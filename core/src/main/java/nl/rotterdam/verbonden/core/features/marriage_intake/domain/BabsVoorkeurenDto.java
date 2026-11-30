package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import java.io.Serializable;
import java.util.List;

public record BabsVoorkeurenDto(Boolean eigen, List<BabsKeuzeDto> voorkeuren,
                                 BabsKeuzeDto toegewezen, boolean toegewezenEigen, long versie) implements Serializable {
    public BabsVoorkeurenDto {
        voorkeuren = List.copyOf(voorkeuren);
    }

    public String omschrijving() {
        if (Boolean.TRUE.equals(eigen)) return "Eigen trouwambtenaar";
        if (voorkeuren.isEmpty()) return "";
        return voorkeuren.stream().map(b -> b.naam().getValue()).collect(java.util.stream.Collectors.joining(", "));
    }
}
