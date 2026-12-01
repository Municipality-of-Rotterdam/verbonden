package nl.rotterdam.verbonden.core.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import nl.rotterdam.verbonden.core.domain.BijlageOpmerking;

@Converter
public class BijlageOpmerkingAttributeConverter implements AttributeConverter<BijlageOpmerking, String> {

    @Override
    public String convertToDatabaseColumn(BijlageOpmerking attribute) {
        return attribute != null ? attribute.getValue() : null;
    }

    @Override
    public BijlageOpmerking convertToEntityAttribute(String dbData) {
        return dbData != null ? new BijlageOpmerking(dbData) : null;
    }
}
