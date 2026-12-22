package nl.rotterdam.verbonden.core.features.dossier_import.application;

import nl.rotterdam.verbonden.core.features.dossier_import.application.Keuzelijst.Waarde;
import nl.rotterdam.verbonden.core.features.dossier_import.application.Kolom.Formaat;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerHuwelijkstype;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerLocatie;
import nl.rotterdam.verbonden.core.features.dossier_import.domain.BeheerTrouwboekje;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.CeremonieTaal;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.RegistratieType;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataValidation;
import org.apache.poi.ss.usermodel.DataValidationHelper;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Name;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Maakt de Excel-template voor de import, met drie tabbladen: Uitleg, Dossiers (kopregel en een voorbeeldrij) en
 * Keuzelijsten. De uitklaplijsten op Dossiers verwijzen naar een bereik dat meegroeit met de lijst op Keuzelijsten:
 * een waarde die onderaan een lijst wordt toegevoegd, staat meteen in de uitklaplijst.
 */
final class TemplateMaker {

    static final String TABBLAD_UITLEG = "Uitleg";
    static final String TABBLAD_KEUZELIJSTEN = "Keuzelijsten";

    /** Het dossiernummer van de voorbeeldrij; aan dit nummer herkent de import de voorbeeldrij en slaat hem over. */
    static final String VOORBEELD_DOSSIERNUMMER = "VOORBEELD-0001";

    /** Tot en met deze rij hebben de kolommen van Dossiers een uitklaplijst. */
    private static final int LAATSTE_RIJ_MET_KEUZELIJST = 5000;

    private static final List<String> STAPPEN = List.of(
            "Zet de export van het oude systeem in een nieuw tabblad van dit bestand, bijvoorbeeld 'Bron'.",
            "Vul het tabblad Dossiers met formules die naar dat tabblad verwijzen, bijvoorbeeld =Bron!C2. Begin in "
                    + "rij 2 en trek de formules door naar beneden, tot de laatste rij van de export.",
            "Zet waarden uit het oude systeem om naar de waarden van de keuzelijsten, bijvoorbeeld "
                    + "=ALS(Bron!F2=\"H\";\"HUWELIJK\";\"GEREGISTREERD_PARTNERSCHAP\"). Bij meer waarden: maak een "
                    + "tabblad met een vertaaltabel en gebruik =X.ZOEKEN(Bron!G2;Vertaling!A:A;Vertaling!B:B).",
            "Datums mogen een Excel-datum zijn of tekst als 31-12-2027 (datum en tijd: 31-12-2027 14:30). Tekst "
                    + "omzetten kan bijvoorbeeld met =DATUMWAARDE(Bron!H2)+TIJDWAARDE(Bron!I2).",
            "Een datum en tijd met tijdzone, zoals 2026-10-26 11:20:00.0000000 +01:00, mag u ongewijzigd overnemen "
                    + "(bijvoorbeeld =Bron!H2). Verbonden rekent die om naar Nederlandse tijd, met zomer- en "
                    + "wintertijd. Reken de tijdzone dus niet zelf om in Excel.",
            "De voorbeeldrij (rij 2 van Dossiers, dossiernummer " + VOORBEELD_DOSSIERNUMMER + ") wordt bij het "
                    + "importeren overgeslagen. U mag hem laten staan of verwijderen.",
            "Sla het bestand op als Excel-werkmap (.xlsx), of met macro's als .xlsm.",
            "Kies in Verbonden bij Dossiers > Import dossiers het bestand en klik op Controleren. Verbeter de fouten "
                    + "en controleer opnieuw. Zijn er geen fouten meer, klik dan op Importeren.");

    private static final List<String> REGELS = List.of(
            "Verbonden vindt de kolommen op hun kop in rij 1: de volgorde maakt niet uit, en hoofdletters, spaties en "
                    + "liggende streepjes ook niet (Notitie_1 is hetzelfde als Notitie 1). Andere kolommen en "
                    + "tabbladen worden genegeerd. Van een formule telt de uitkomst.",
            "Een lege rij wordt overgeslagen. Een rij met een dossiernummer dat al in Verbonden bestaat, wordt niet "
                    + "verwerkt: het resultaat noemt de kolommen waarin de rij van het dossier verschilt.",
            "Een keuzelijst uitbreiden: voeg op het tabblad Keuzelijsten onderaan de lijst een waarde toe. De "
                    + "uitklaplijst op Dossiers groeit mee. Een huwelijkstype, locatie of trouwboekje moet ook in "
                    + "beheer bestaan; Registratietype, Taal en Status kent Verbonden alleen met de waarden die er nu "
                    + "staan. Verbonden accepteert in die drie lijsten ook de omschrijving, zoals 'Geregistreerd "
                    + "partnerschap'.",
            "Betalingen worden niet geïmporteerd: een geïmporteerd dossier heeft geen openstaand bedrag.");

    private TemplateMaker() {
    }

    static byte[] maak(List<BeheerHuwelijkstype> huwelijkstypen, List<BeheerLocatie> locaties,
                       List<BeheerTrouwboekje> trouwboekjes) {
        Map<Keuzelijst, List<Waarde>> lijsten = new EnumMap<>(Keuzelijst.class);
        for (Keuzelijst lijst : Keuzelijst.values()) {
            lijsten.put(lijst, lijst.vasteWaarden());
        }
        lijsten.put(Keuzelijst.HUWELIJKSTYPE, huwelijkstypen.stream()
                .sorted(Comparator.comparing(BeheerHuwelijkstype::titel))
                .map(type -> new Waarde(type.titel(), type.soort().getLabel()
                        + (type.active() ? "" : ", niet actief")))
                .toList());
        lijsten.put(Keuzelijst.LOCATIE, locaties.stream()
                .map(BeheerLocatie::naam)
                .sorted()
                .map(naam -> new Waarde(naam, ""))
                .toList());
        lijsten.put(Keuzelijst.TROUWBOEKJE, trouwboekjes.stream()
                .map(BeheerTrouwboekje::naam)
                .sorted()
                .map(naam -> new Waarde(naam, ""))
                .toList());

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream uit = new ByteArrayOutputStream()) {
            Stijlen stijlen = new Stijlen(workbook);
            maakUitleg(workbook.createSheet(TABBLAD_UITLEG), stijlen);
            Sheet dossiers = workbook.createSheet(XlsxLezer.TABBLAD_DOSSIERS);
            maakKeuzelijsten(workbook, workbook.createSheet(TABBLAD_KEUZELIJSTEN), lijsten, stijlen);
            maakDossiers(dossiers, stijlen, voorbeeld(huwelijkstypen, locaties));
            workbook.write(uit);
            return uit.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void maakUitleg(Sheet sheet, Stijlen stijlen) {
        sheet.setColumnWidth(0, 32 * 256);
        sheet.setColumnWidth(1, 12 * 256);
        sheet.setColumnWidth(2, 30 * 256);
        sheet.setColumnWidth(3, 18 * 256);
        sheet.setColumnWidth(4, 90 * 256);
        int rij = 0;
        tekst(sheet.createRow(rij++), 0, "Dossiers importeren in Verbonden", stijlen.titel);
        rij++;
        tekst(sheet.createRow(rij++), 0, "Zo werkt het", stijlen.kop);
        for (int stap = 0; stap < STAPPEN.size(); stap++) {
            tekst(sheet.createRow(rij++), 0, (stap + 1) + ". " + STAPPEN.get(stap), null);
        }
        rij++;
        tekst(sheet.createRow(rij++), 0, "Goed om te weten", stijlen.kop);
        for (String regel : REGELS) {
            tekst(sheet.createRow(rij++), 0, "• " + regel, null);
        }
        rij++;
        tekst(sheet.createRow(rij++), 0, "De kolommen van het tabblad Dossiers", stijlen.kop);
        Row kopregel = sheet.createRow(rij++);
        List<String> koppen = List.of("Kolom", "Verplicht", "Formaat", "Keuzelijst", "Uitleg");
        for (int kolom = 0; kolom < koppen.size(); kolom++) {
            tekst(kopregel, kolom, koppen.get(kolom), stijlen.kopregel);
        }
        for (Kolom kolom : Kolommen.ALLE) {
            Row row = sheet.createRow(rij++);
            tekst(row, 0, kolom.kop(), stijlen.omloop);
            tekst(row, 1, kolom.verplicht() ? "Ja" : "Nee", stijlen.omloop);
            tekst(row, 2, kolom.formaat().omschrijving(), stijlen.omloop);
            tekst(row, 3, kolom.keuzelijst() == null ? "" : kolom.keuzelijst().naam(), stijlen.omloop);
            tekst(row, 4, kolom.uitleg(), stijlen.omloop);
        }
    }

    private static void maakKeuzelijsten(Workbook workbook, Sheet sheet, Map<Keuzelijst, List<Waarde>> lijsten,
                                         Stijlen stijlen) {
        Row kopregel = sheet.createRow(0);
        int kolom = 0;
        for (Keuzelijst lijst : Keuzelijst.values()) {
            tekst(kopregel, kolom, lijst.naam(), stijlen.kopregel);
            tekst(kopregel, kolom + 1, "Omschrijving", stijlen.kopregel);
            List<Waarde> waarden = lijsten.get(lijst);
            for (int index = 0; index < waarden.size(); index++) {
                Row row = sheet.getRow(index + 1) != null ? sheet.getRow(index + 1) : sheet.createRow(index + 1);
                tekst(row, kolom, waarden.get(index).waarde(), null);
                tekst(row, kolom + 1, waarden.get(index).omschrijving(), null);
            }
            sheet.setColumnWidth(kolom, 30 * 256);
            sheet.setColumnWidth(kolom + 1, 30 * 256);

            // Het bereik loopt van rij 2 tot de laatste gevulde cel van de kolom (de kop telt COUNTA mee).
            String letter = CellReference.convertNumToColString(kolom);
            Name naam = workbook.createName();
            naam.setNameName(bereik(lijst));
            naam.setRefersToFormula("OFFSET(" + TABBLAD_KEUZELIJSTEN + "!$" + letter + "$2,0,0,MAX(1,COUNTA("
                    + TABBLAD_KEUZELIJSTEN + "!$" + letter + ":$" + letter + ")-1),1)");
            kolom += 3;
        }
        sheet.createFreezePane(0, 1);
    }

    private static void maakDossiers(Sheet sheet, Stijlen stijlen, Map<Kolom, Object> voorbeeld) {
        Row kopregel = sheet.createRow(0);
        Row voorbeeldrij = sheet.createRow(1);
        DataValidationHelper validaties = sheet.getDataValidationHelper();
        for (int index = 0; index < Kolommen.ALLE.size(); index++) {
            Kolom kolom = Kolommen.ALLE.get(index);
            tekst(kopregel, index, kolom.kop(), kolom.verplicht() ? stijlen.kopregelVerplicht : stijlen.kopregel);
            CellStyle stijl = stijlen.voor(kolom.formaat());
            sheet.setDefaultColumnStyle(index, stijl);
            sheet.setColumnWidth(index, Math.max(14, kolom.kop().length() + 4) * 256);

            Object waarde = voorbeeld.get(kolom);
            if (waarde instanceof LocalDateTime datumTijd) {
                voorbeeldrij.createCell(index).setCellValue(datumTijd);
                voorbeeldrij.getCell(index).setCellStyle(stijl);
            } else if (waarde instanceof LocalDate datum) {
                voorbeeldrij.createCell(index).setCellValue(datum);
                voorbeeldrij.getCell(index).setCellStyle(stijl);
            } else if (waarde instanceof Integer getal) {
                voorbeeldrij.createCell(index).setCellValue(getal);
                voorbeeldrij.getCell(index).setCellStyle(stijl);
            } else if (waarde != null) {
                tekst(voorbeeldrij, index, waarde.toString(), stijl);
            }

            if (kolom.keuzelijst() != null) {
                DataValidation validatie = validaties.createValidation(
                        validaties.createFormulaListConstraint(bereik(kolom.keuzelijst())),
                        new CellRangeAddressList(1, LAATSTE_RIJ_MET_KEUZELIJST - 1, index, index));
                validatie.setErrorStyle(DataValidation.ErrorStyle.WARNING);
                validatie.createErrorBox("Niet in de keuzelijst", "Deze waarde staat niet in de keuzelijst "
                        + kolom.keuzelijst().naam() + " op het tabblad " + TABBLAD_KEUZELIJSTEN
                        + ". Verbonden accepteert alleen waarden uit de lijst.");
                validatie.setShowErrorBox(true);
                sheet.addValidationData(validatie);
            }
        }
        kopregel.setHeightInPoints(45);
        sheet.createFreezePane(1, 1);
    }

    /**
     * Een voorbeeldrij die door de controle komt, met het eerste huwelijkstype en de eerste locatie uit beheer.
     */
    private static Map<Kolom, Object> voorbeeld(List<BeheerHuwelijkstype> huwelijkstypen,
                                                List<BeheerLocatie> locaties) {
        Map<Kolom, Object> voorbeeld = new HashMap<>();
        voorbeeld.put(Kolommen.DOSSIERNUMMER, VOORBEELD_DOSSIERNUMMER);
        voorbeeld.put(Kolommen.REGISTRATIETYPE, RegistratieType.HUWELIJK.name());
        huwelijkstypen.stream()
                .filter(BeheerHuwelijkstype::active)
                .min(Comparator.comparing(BeheerHuwelijkstype::titel))
                .ifPresent(type -> {
                    voorbeeld.put(Kolommen.HUWELIJKSTYPE, type.titel());
                    voorbeeld.put(Kolommen.AANTAL_BEZOEKERS, type.soort().getMinAantalBezoekers());
                });
        voorbeeld.put(Kolommen.TAAL, CeremonieTaal.NEDERLANDS.name());
        voorbeeld.put(Kolommen.STATUS, DossierStatus.INGEDIEND.name());
        voorbeeld.put(Kolommen.AANGEMAAKT_OP, LocalDateTime.of(2026, 11, 2, 10, 15));
        voorbeeld.put(Kolommen.INGEDIEND_OP, LocalDateTime.of(2026, 11, 3, 9, 30));
        locaties.stream()
                .map(BeheerLocatie::naam)
                .sorted()
                .findFirst()
                .ifPresent(locatie -> {
                    voorbeeld.put(Kolommen.LOCATIE, locatie);
                    voorbeeld.put(Kolommen.DATUM_TIJD_CEREMONIE, LocalDateTime.of(2027, 6, 18, 11, 0));
                    voorbeeld.put(Kolommen.DUUR_IN_MINUTEN, 30);
                });
        voorbeeld.put(Kolommen.RINGEN_UITWISSELEN, "Ja");
        voorbeeld.put(Kolommen.MUZIEK, "Nee");
        voorbeeld.put(Kolommen.INTERNATIONALE_AKTE, "Nee");
        Kolommen.PartnerKolommen partner1 = Kolommen.PARTNERS.get(0);
        voorbeeld.put(partner1.bsn(), "999999540");
        voorbeeld.put(partner1.voornamen(), "Jan");
        voorbeeld.put(partner1.achternaam(), "Jansen");
        voorbeeld.put(partner1.geboortedatum(), LocalDate.of(1990, 5, 1));
        voorbeeld.put(partner1.telefoonnummer(), "0612345678");
        voorbeeld.put(partner1.emailadres(), "jan.jansen@example.com");
        Kolommen.PartnerKolommen partner2 = Kolommen.PARTNERS.get(1);
        voorbeeld.put(partner2.bsn(), "999999527");
        voorbeeld.put(partner2.voornamen(), "Fatima");
        voorbeeld.put(partner2.achternaam(), "El Amrani");
        voorbeeld.put(partner2.geboortedatum(), LocalDate.of(1992, 8, 14));
        Kolommen.GetuigeKolommen getuige1 = Kolommen.GETUIGEN.get(0);
        voorbeeld.put(getuige1.volledigeNaam(), "Piet de Vries");
        voorbeeld.put(getuige1.postcode(), "3011 AD");
        voorbeeld.put(getuige1.woonplaats(), "Rotterdam");
        voorbeeld.put(getuige1.land(), "Nederland");
        voorbeeld.put(Kolommen.GETUIGEN.get(1).volledigeNaam(), "Anna Bakker");
        voorbeeld.put(Kolommen.NOTITIES.get(0), "Paar wil graag een korte toespraak.");
        return voorbeeld;
    }

    private static String bereik(Keuzelijst lijst) {
        return "lijst_" + lijst.naam();
    }

    private static void tekst(Row row, int kolom, String tekst, CellStyle stijl) {
        var cel = row.createCell(kolom);
        cel.setCellValue(tekst);
        if (stijl != null) {
            cel.setCellStyle(stijl);
        }
    }

    /**
     * De celopmaak van de template. Tekstkolommen zijn als tekst opgemaakt, zodat Excel een BSN of telefoonnummer
     * niet als getal opslaat en de voorloopnul verliest.
     */
    private static final class Stijlen {

        private final CellStyle titel;
        private final CellStyle kop;
        private final CellStyle kopregel;
        private final CellStyle kopregelVerplicht;
        private final CellStyle omloop;
        private final Map<Formaat, CellStyle> perFormaat = new EnumMap<>(Formaat.class);

        Stijlen(Workbook workbook) {
            Font groot = workbook.createFont();
            groot.setBold(true);
            groot.setFontHeightInPoints((short) 16);
            titel = workbook.createCellStyle();
            titel.setFont(groot);

            Font vet = workbook.createFont();
            vet.setBold(true);
            kop = workbook.createCellStyle();
            kop.setFont(vet);

            kopregel = workbook.createCellStyle();
            kopregel.setFont(vet);
            kopregel.setWrapText(true);
            kopregel.setVerticalAlignment(VerticalAlignment.TOP);
            kopregel.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            kopregel.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            kopregelVerplicht = workbook.createCellStyle();
            kopregelVerplicht.cloneStyleFrom(kopregel);
            kopregelVerplicht.setFillForegroundColor(IndexedColors.LIGHT_ORANGE.getIndex());

            omloop = workbook.createCellStyle();
            omloop.setWrapText(true);
            omloop.setVerticalAlignment(VerticalAlignment.TOP);

            short tekstformaat = workbook.createDataFormat().getFormat("@");
            for (Formaat formaat : Formaat.values()) {
                CellStyle stijl = workbook.createCellStyle();
                stijl.setDataFormat(switch (formaat) {
                    case DATUM -> workbook.createDataFormat().getFormat("dd-mm-yyyy");
                    case DATUM_TIJD -> workbook.createDataFormat().getFormat("dd-mm-yyyy hh:mm");
                    case GETAL -> workbook.createDataFormat().getFormat("0");
                    case TEKST, JA_NEE, KEUZE -> tekstformaat;
                });
                perFormaat.put(formaat, stijl);
            }
        }

        CellStyle voor(Formaat formaat) {
            return perFormaat.get(formaat);
        }
    }
}
