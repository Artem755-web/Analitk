
package com.example.Analitik.ETL.extrcat.extrac.extractors;

import com.example.Analitik.ETL.extrcat.extrac.extractors.DTO.ExtractRequest;
import com.example.Analitik.ETL.extrcat.extrac.extractors.DTO.ExtractedRecord;
import com.example.Analitik.ETL.extrcat.extrac.extractors.enums.SourceType;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@Component
@RequiredArgsConstructor
public class CsvExtract implements DataSourceExtractor {

    private static final long MAX_FILE_SIZE = 50 * 1024 * 1024;

    private static final long MAX_RECORDS = 100_000;

    @Override
    public SourceType getSourceType() {
        return SourceType.CSV;
    }

    @Override
    public List<ExtractedRecord> extract(ExtractRequest request) {

        // 1. Перевірка запиту

        if (request == null ||
                request.sourceName() == null ||
                request.sourceName().isBlank()) {

            throw new IllegalArgumentException(
                    "CSV file path is required!"
            );
        }

        // 2. Отримання шляху

        Path path = Path.of(request.sourceName())
                .toAbsolutePath()
                .normalize();

        // 3. Перевірка існування

        if (!Files.exists(path)) {
            throw new IllegalArgumentException(
                    "CSV file does not exist!"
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
                    "CSV file is not readable!"
            );
        }

        // 6. Перевірка розширення

        String fileName = path.getFileName()
                .toString()
                .toLowerCase(Locale.ROOT);

        if (!fileName.endsWith(".csv")) {
            throw new IllegalArgumentException(
                    "File must have CSV extension!"
            );
        }

        try {

            // 7. Перевірка розміру

            long fileSize = Files.size(path);

            if (fileSize == 0) {
                throw new IllegalArgumentException(
                        "CSV file is empty!"
                );
            }

            if (fileSize > MAX_FILE_SIZE) {
                throw new IllegalArgumentException(
                        "CSV file exceeds maximum size of 50 MB!"
                );
            }

            List<ExtractedRecord> records = new ArrayList<>();

            // 8. Читання CSV

            try (
                    BufferedReader reader = Files.newBufferedReader(
                            path,
                            StandardCharsets.UTF_8
                    );

                    CSVParser parser = CSVFormat.DEFAULT.builder()
                            .setHeader()
                            .setSkipHeaderRecord(true)
                            .setIgnoreEmptyLines(true)
                            .setTrim(true)
                            .get()
                            .parse(reader)
            ) {

                // 9. Отримання заголовків

                List<String> headers = parser.getHeaderNames();

                if (headers.isEmpty()) {
                    throw new IllegalArgumentException(
                            "CSV file does not contain headers!"
                    );
                }

                // 10. Перевірка заголовків

                Set<String> uniqueHeaders = new HashSet<>();

                for (String header : headers) {

                    if (header == null || header.isBlank()) {
                        throw new IllegalArgumentException(
                                "CSV contains empty header!"
                        );
                    }

                    if (!uniqueHeaders.add(
                            header.toLowerCase(Locale.ROOT))) {

                        throw new IllegalArgumentException(
                                "CSV contains duplicate headers: " + header
                        );
                    }
                }

                // 11. Обробка записів

                for (CSVRecord csvRecord : parser) {

                    if (records.size() >= MAX_RECORDS) {
                        throw new IllegalArgumentException(
                                "CSV exceeds maximum record count!"
                        );
                    }

                    // 12. Перевірка структури запису

                    if (!csvRecord.isConsistent()) {
                        throw new IllegalArgumentException(
                                "Invalid CSV record at line: " +
                                        csvRecord.getRecordNumber()
                        );
                    }

                    Map<String, Object> data = new LinkedHashMap<>();

                    // 13. Отримання значень

                    for (String header : headers) {

                        String value = csvRecord.get(header);

                        data.put(header, value);
                    }

                    // 14. Додаткова інформація

                    data.put("recordNumber",
                            csvRecord.getRecordNumber());

                    data.put("fileName", fileName);

                    data.put("fileSize", fileSize);

                    // 15. Формування ExtractedRecord

                    records.add(
                            new ExtractedRecord(
                                    "record-" + csvRecord.getRecordNumber(),
                                    SourceType.CSV,
                                    data
                            )
                    );
                }
            }

            // 16. Перевірка результату

            if (records.isEmpty()) {
                throw new IllegalArgumentException(
                        "CSV file contains no records!"
                );
            }

            return records;

        } catch (IOException e) {

            throw new RuntimeException(
                    "Failed to extract CSV!",
                    e
            );
        }
    }
}
