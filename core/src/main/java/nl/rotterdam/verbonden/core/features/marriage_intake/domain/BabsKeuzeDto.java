package nl.rotterdam.verbonden.core.features.marriage_intake.domain;

import java.io.Serializable;
import nl.rotterdam.verbonden.core.domain.PersonFullName;

public record BabsKeuzeDto(long id, PersonFullName naam, String fotoUrl) implements Serializable {
}
