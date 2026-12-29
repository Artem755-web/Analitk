
package com.example.Analitik.ETL.extrcat.extrac.extractors;

import com.example.Analitik.ETL.extrcat.extrac.extractors.DTO.ExtractRequest;
import com.example.Analitik.ETL.extrcat.extrac.extractors.DTO.ExtractedRecord;
import com.example.Analitik.ETL.extrcat.extrac.extractors.enums.SourceType;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@Component
@RequiredArgsConstructor
public class ExcelExtractor implements DataSourceExtractor {

    private static final long MAX_FILE_SIZE = 50 * 1024 * 1024;

    private static final int MAX_SHEETS = 100;

    private static final int MAX_ROWS = 100_000;

    @Override
    public SourceType getSourceType() {
        return SourceType.EXCEL;
    }

    @Override
    public List<ExtractedRecord> extract(ExtractRequest request) {

        // 1. Перевірка запиту

        if (request == null ||
                request.sourceName() == null ||
                request.sourceName().isBlank()) {

            throw new IllegalArgumentException(
                    "Excel file path is required!"
            );
        }

        // 2. Отримання шляху

        Path path = Path.of(request.sourceName())
                .toAbsolutePath()
                .normalize();

        // 3. Перевірка існування файлу

        if (!Files.exists(path)) {
            throw new IllegalArgumentException(
                    "Excel file does not exist!"
            );
        }

        // 4. Перевірка типу файлу

        if (!Files.isRegularFile(path)) {
            throw new IllegalArgumentException(
                    "Path must point to a regular file!"
            );
        }

        // 5. Перевірка доступності

        if (!Files.isReadable(path)) {
            throw new IllegalArgumentException(
                    "Excel file is not readable!"
            );
        }

        // 6. Перевірка розширення

        String fileName = path.getFileName()
                .toString()
                .toLowerCase(Locale.ROOT);

        if (!fileName.endsWith(".xlsx") &&
                !fileName.endsWith(".xls")) {

            throw new IllegalArgumentException(
                    "Only XLSX and XLS files are supported!"
            );
        }

        try {

            // 7. Перевірка розміру

            long fileSize = Files.size(path);

            if (fileSize == 0) {
                throw new IllegalArgumentException(
                        "Excel file is empty!"
                );
            }

            if (fileSize > MAX_FILE_SIZE) {
                throw new IllegalArgumentException(
                        "Excel file exceeds maximum size of 50 MB!"
                );
            }

            List<ExtractedRecord> records = new ArrayList<>();

            // 8. Відкриття Workbook

            try (Workbook workbook = WorkbookFactory.create(path.toFile())) {

                // 9. Перевірка кількості аркушів

                int sheetCount = workbook.getNumberOfSheets();

                if (sheetCount == 0) {
                    throw new IllegalArgumentException(
                            "Excel workbook contains no sheets!"
                    );
                }

                if (sheetCount > MAX_SHEETS) {
                    throw new IllegalArgumentException(
                            "Excel workbook exceeds maximum sheet count!"
                    );
                }

                // 10. Форматування значень комірок

                DataFormatter formatter =
                        new DataFormatter(Locale.ROOT);

                FormulaEvaluator evaluator =
                        workbook.getCreationHelper()
                                .createFormulaEvaluator();

                // 11. Обробка кожного аркуша

                for (int sheetIndex = 0;
                     sheetIndex < sheetCount;
                     sheetIndex++) {

                    Sheet sheet = workbook.getSheetAt(sheetIndex);

                    // Перевірка порожнього аркуша

                    if (sheet.getPhysicalNumberOfRows() == 0) {
                        continue;
                    }

                    // 12. Отримання заголовків

                    Row headerRow = sheet.getRow(0);

                    if (headerRow == null) {
                        continue;
                    }

                    List<String> headers =
                            extractHeaders(headerRow, formatter, evaluator);

                    if (headers.isEmpty()) {
                        continue;
                    }

                    // 13. Обробка рядків

                    int firstRow = headerRow.getRowNum() + 1;

                    int lastRow = sheet.getLastRowNum();

                    if (lastRow - firstRow + 1 > MAX_ROWS) {
                        throw new IllegalArgumentException(
                                "Excel sheet exceeds maximum row count!"
                        );
                    }

                    for (int rowIndex = firstRow;
                         rowIndex <= lastRow;
                         rowIndex++) {

                        Row row = sheet.getRow(rowIndex);

                        if (row == null || isEmptyRow(row, formatter, evaluator)) {
                            continue;
                        }

                        Map<String, Object> data = new LinkedHashMap<>();

                        // 14. Отримання значень комірок

                        for (int columnIndex = 0;
                             columnIndex < headers.size();
                             columnIndex++) {

                            Cell cell = row.getCell(
                                    columnIndex,
                                    Row.MissingCellPolicy.RETURN_BLANK_AS_NULL
                            );

                            String value = cell == null
                                    ? null
                                    : formatter.formatCellValue(
                                    cell,
                                    evaluator
                            );

                            data.put(headers.get(columnIndex), value);
                        }

                        // 15. Додаткова інформація

                        data.put("sheetName", sheet.getSheetName());

                        data.put("rowNumber", rowIndex + 1);

                        data.put("fileName", fileName);

                        data.put("fileSize", fileSize);

                        // 16. Формування ExtractedRecord

                        records.add(
                                new ExtractedRecord(
                                        sheet.getSheetName() + "-row-" +
                                                (rowIndex + 1),
                                        SourceType.EXCEL,
                                        data
                                )
                        );
                    }
                }
            }

            // 17. Перевірка результату

            if (records.isEmpty()) {
                throw new IllegalArgumentException(
                        "No data found in Excel workbook!"
                );
            }

            return records;

        } catch (IOException e) {

            throw new RuntimeException(
                    "Failed to extract Excel file!",
                    e
            );

        } catch (org.apache.poi.EncryptedDocumentException e) {

            throw new IllegalArgumentException(
                    "Encrypted Excel files are not supported!",
                    e
            );
        }
    }

    // Отримання заголовків стовпців

    private List<String> extractHeaders(
            Row headerRow,
            DataFormatter formatter,
            FormulaEvaluator evaluator) {

        List<String> headers = new ArrayList<>();

        int lastCell = headerRow.getLastCellNum();

        if (lastCell <= 0) {
            return headers;
        }

        Set<String> uniqueHeaders = new HashSet<>();

        for (int i = 0; i < lastCell; i++) {

            Cell cell = headerRow.getCell(
                    i,
                    Row.MissingCellPolicy.RETURN_BLANK_AS_NULL
            );

            String header = cell == null
                    ? ""
                    : formatter.formatCellValue(cell, evaluator).trim();

            if (header.isBlank()) {
                header = "column_" + (i + 1);
            }

            // Забезпечення унікальності заголовків

            String originalHeader = header;

            int duplicate = 1;

            while (!uniqueHeaders.add(header.toLowerCase(Locale.ROOT))) {
                header = originalHeader + "_" + duplicate++;
            }

            headers.add(header);
        }

        return headers;
    }

    // Перевірка порожнього рядка

    private boolean isEmptyRow(
            Row row,
            DataFormatter formatter,
            FormulaEvaluator evaluator) {

        for (Cell cell : row) {

            String value = formatter.formatCellValue(
                    cell,
                    evaluator
            );

            if (!value.isBlank()) {
                return false;
            }
        }

        return true;
    }
}
