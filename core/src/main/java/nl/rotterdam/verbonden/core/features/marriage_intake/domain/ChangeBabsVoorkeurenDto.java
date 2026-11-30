package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import java.io.Serializable;
import java.util.List;

public record ChangeBabsVoorkeurenDto(Boolean eigen, List<Long> voorkeuren, Long verwachteVersie) implements Serializable {
    public ChangeBabsVoorkeurenDto(Boolean eigen, List<Long> voorkeuren) {
        this(eigen, voorkeuren, null);
    }
    public ChangeBabsVoorkeurenDto {
        voorkeuren = List.copyOf(voorkeuren);
    }
}
