package ch.mvurdorf.platform.supporter;

import lombok.RequiredArgsConstructor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class SupporterExcelService {

    /**
     * Last column; all columns before it are auto-sized, the (long) note gets a fixed width.
     */
    private static final int NOTIZ_COL = 10;

    private final SupporterService supporterService;

    public InputStream export() throws IOException {
        try (var workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet("Supporters");
            var header = sheet.createRow(0);

            header.createCell(0).setCellValue("Typ");
            header.createCell(1).setCellValue("Anrede");
            header.createCell(2).setCellValue("Vorname");
            header.createCell(3).setCellValue("Nachname");
            header.createCell(4).setCellValue("Strasse");
            header.createCell(5).setCellValue("PLZ/Ort");
            header.createCell(6).setCellValue("Land");
            header.createCell(7).setCellValue("Email");
            header.createCell(8).setCellValue("Kommunikation per Post");
            header.createCell(9).setCellValue("kommunikation per Email");
            header.createCell(NOTIZ_COL).setCellValue("Interne Notiz");

            int rowIndex = 1;
            for (var dto : supporterService.fetchAll()) {
                var row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(dto.type().getDescription());
                row.createCell(1).setCellValue(dto.anrede());
                row.createCell(2).setCellValue(dto.vorname());
                row.createCell(3).setCellValue(dto.nachname());
                row.createCell(4).setCellValue(dto.getStrasseWithNr());
                row.createCell(5).setCellValue(dto.getPlzOrt());
                row.createCell(6).setCellValue(dto.countryCode());
                row.createCell(7).setCellValue(dto.email());
                row.createCell(8).setCellValue(dto.kommunikationPost() ? "x" : "");
                row.createCell(9).setCellValue(dto.kommunikationEmail() ? "x" : "");
                row.createCell(NOTIZ_COL).setCellValue(dto.interneNotiz());
            }
            IntStream.range(0, NOTIZ_COL).forEach(sheet::autoSizeColumn);
            sheet.setColumnWidth(NOTIZ_COL, 60 * 256); // fixed width, notes can be long

            var stream = new ByteArrayOutputStream();
            workbook.write(stream);
            return new ByteArrayInputStream(stream.toByteArray());
        }
    }

}
