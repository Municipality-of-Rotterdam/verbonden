package nl.rotterdam.verbonden.core.features.dossier_import.application;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Leest de rijen van het tabblad Dossiers. Kolommen worden op hun kop gevonden, niet op hun plaats; andere kolommen
 * en tabbladen worden genegeerd. Van een formule telt de uitkomst die Excel bij het opslaan heeft bewaard, zodat een
 * tabblad dat met formules naar een ander tabblad verwijst gewoon werkt.
 */
final class XlsxLezer {

    static final String TABBLAD_DOSSIERS = "Dossiers";

    /**
     * Een gelezen rij.
     *
     * @param rij     het rijnummer zoals Excel het toont
     * @param waarden de niet-lege cellen per kolom
     */
    record GelezenRij(int rij, Map<Kolom, Celwaarde> waarden) {
    }

    /**
     * @param kolommen de kolommen die in het bestand staan
     */
    record Gelezen(List<String> bestandsfouten, List<Kolom> kolommen, List<GelezenRij> rijen) {

        static Gelezen fout(String fout) {
            return new Gelezen(List.of(fout), List.of(), List.of());
        }
    }

    /**
     * De inhoud van een niet-lege cel.
     *
     * @param tekst     de waarde als tekst; een getal zonder decimalen zonder {@code .0}
     * @param getal     de waarde als getal, als de cel een getal bevat; Excel bewaart een datum ook als getal
     * @param formuleFout de foutwaarde van een formule, zoals {@code #N/B}; dan zijn de andere velden {@code null}
     */
    record Celwaarde(String tekst, Double getal, String formuleFout) {

        LocalDateTime alsDatumTijd() {
            return DateUtil.getLocalDateTime(getal, false, true);
        }
    }

    private XlsxLezer() {
    }

    static Gelezen lees(byte[] xlsx) {
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            return lees(workbook);
        } catch (IOException | RuntimeException e) {
            // POI gooit bij een bestand dat geen xlsx is verschillende RuntimeExceptions.
            return Gelezen.fout("Het bestand kan niet worden gelezen. Is het een Excel-bestand (.xlsx)?");
        }
    }

    private static Gelezen lees(Workbook workbook) {
        Sheet sheet = workbook.getSheet(TABBLAD_DOSSIERS);
        if (sheet == null) {
            return Gelezen.fout("Het bestand heeft geen tabblad '" + TABBLAD_DOSSIERS + "'.");
        }
        Row kopregel = sheet.getRow(sheet.getFirstRowNum());
        if (kopregel == null) {
            return Gelezen.fout("Het tabblad '" + TABBLAD_DOSSIERS + "' is leeg.");
        }

        Map<String, Kolom> kolomPerSleutel = new HashMap<>();
        Kolommen.ALLE.forEach(kolom -> kolomPerSleutel.put(Kolom.sleutel(kolom.kop()), kolom));
        Map<Integer, Kolom> kolomPerIndex = new LinkedHashMap<>();
        List<String> fouten = new ArrayList<>();
        for (Cell cel : kopregel) {
            Celwaarde kop = waarde(cel);
            if (kop == null || kop.tekst() == null) {
                continue;
            }
            Kolom kolom = kolomPerSleutel.get(Kolom.sleutel(kop.tekst()));
            if (kolom == null) {
                continue;
            }
            if (kolomPerIndex.containsValue(kolom)) {
                fouten.add("De kolom '" + kolom.kop() + "' staat meer dan één keer in de kopregel.");
            }
            kolomPerIndex.put(cel.getColumnIndex(), kolom);
        }
        Kolommen.ALLE.stream()
                .filter(Kolom::verplicht)
                .filter(kolom -> !kolomPerIndex.containsValue(kolom))
                .forEach(kolom -> fouten.add("De verplichte kolom '" + kolom.kop() + "' ontbreekt in rij 1."));
        if (!fouten.isEmpty()) {
            return new Gelezen(fouten, List.of(), List.of());
        }

        List<GelezenRij> rijen = new ArrayList<>();
        for (int index = kopregel.getRowNum() + 1; index <= sheet.getLastRowNum(); index++) {
            Row row = sheet.getRow(index);
            if (row == null) {
                continue;
            }
            Map<Kolom, Celwaarde> waarden = new LinkedHashMap<>();
            kolomPerIndex.forEach((kolomIndex, kolom) -> {
                Celwaarde waarde = waarde(row.getCell(kolomIndex));
                if (waarde != null) {
                    waarden.put(kolom, waarde);
                }
            });
            if (!waarden.isEmpty()) {
                rijen.add(new GelezenRij(index + 1, waarden));
            }
        }
        return new Gelezen(List.of(), List.copyOf(kolomPerIndex.values()), rijen);
    }

    /**
     * De inhoud van een cel, of {@code null} als die leeg is. Een formule die lege tekst geeft is ook leeg.
     */
    private static Celwaarde waarde(Cell cel) {
        if (cel == null) {
            return null;
        }
        CellType type = cel.getCellType() == CellType.FORMULA ? cel.getCachedFormulaResultType() : cel.getCellType();
        return switch (type) {
            case STRING -> {
                String tekst = cel.getStringCellValue().strip();
                yield tekst.isEmpty() ? null : new Celwaarde(tekst, null, null);
            }
            case NUMERIC -> {
                double getal = cel.getNumericCellValue();
                yield new Celwaarde(BigDecimal.valueOf(getal).stripTrailingZeros().toPlainString(), getal, null);
            }
            case BOOLEAN -> new Celwaarde(cel.getBooleanCellValue() ? "Ja" : "Nee", null, null);
            case ERROR -> new Celwaarde(null, null, FormulaError.forInt(cel.getErrorCellValue()).getString());
            default -> null;
        };
    }
}
