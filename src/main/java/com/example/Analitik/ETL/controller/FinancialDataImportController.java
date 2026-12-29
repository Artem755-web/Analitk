package com.example.Analitik.ETL.controller;

import com.example.Analitik.ETL.extrcat.Job.ETLJobResult;
import com.example.Analitik.ETL.extrcat.Job.ETLJobService;
import com.example.Analitik.ETL.extrcat.Transform.RawFinancialRecord;
import com.example.Analitik.ETL.extrcat.extrac.extractors.DataSourceExtractor;
import com.example.Analitik.ETL.extrcat.extrac.extractors.DTO.ExtractRequest;
import com.example.Analitik.ETL.extrcat.extrac.extractors.DTO.ExtractedRecord;
import com.example.Analitik.ETL.extrcat.extrac.extractors.enums.SourceType;
import com.example.Analitik.chat.service.AiChatService;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/data")
@RequiredArgsConstructor
@Slf4j
public class FinancialDataImportController {

    private static final long MAX_FILE_SIZE = 20L * 1024 * 1024;
    private static final Pattern HEADER_CLEANER = Pattern.compile("[^\\p{L}\\p{N}]");
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("dd.MM.uuuu"),
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd/MM/uuuu"),
            DateTimeFormatter.ofPattern("d.M.uuuu")
    );

    private final List<DataSourceExtractor> extractors;
    private final ETLJobService etlJobService;
    private final AiChatService aiChatService;

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportResponse> importFile(
            @RequestParam @NotNull Long companyId,
            @RequestPart("file") MultipartFile file,
            Authentication authentication
    ) throws IOException {
        Long userId = aiChatService.requireUserId(authentication);
        aiChatService.requireCompanyAccess(userId, companyId);

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Оберіть непорожній файл для імпорту.");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Максимальний розмір файлу — 20 MB.");
        }

        String originalName = Optional.ofNullable(file.getOriginalFilename()).orElse("upload");
        String lowerName = originalName.toLowerCase(Locale.ROOT);
        SourceType sourceType = resolveSourceType(lowerName);
        String suffix = switch (sourceType) {
            case CSV -> ".csv";
            case EXCEL -> lowerName.endsWith(".xls") ? ".xls" : ".xlsx";
            case PDF -> ".pdf";
            default -> throw new IllegalArgumentException("Непідтримуваний тип файлу.");
        };

        Path tempFile = Files.createTempFile("analitik-import-", suffix);
        try {
            file.transferTo(tempFile.toFile());
            DataSourceExtractor extractor = extractors.stream()
                    .filter(candidate -> candidate.getSourceType() == sourceType)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Для цього типу файлу немає ETL-extractor."));

            List<ExtractedRecord> extracted = extractor.extract(
                    new ExtractRequest(sourceType, tempFile.toString(), null, null, 0, 0)
            );
            List<RawFinancialRecord> rawRecords = sourceType == SourceType.PDF
                    ? mapPdfRecords(extracted)
                    : mapTabularRecords(extracted);

            if (rawRecords.isEmpty()) {
                throw new IllegalArgumentException(
                        "У файлі не знайдено фінансових рядків. Перевір заголовки та формат даних."
                );
            }

            ETLJobResult result = etlJobService.execute(rawRecords, companyId);
            log.info("File import completed: companyId={}, fileName={}, jobId={}, saved={}",
                    companyId, safeFileName(originalName), result.jobId(), result.loadedRecords());

            return ResponseEntity.ok(ImportResponse.from(result, safeFileName(originalName), sourceType));
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            log.error("Financial file import failed for company {} and file {}", companyId,
                    safeFileName(originalName), exception);
            throw new IllegalStateException("Не вдалося імпортувати файл. Перевір формат і журнал сервера.", exception);
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }

    private SourceType resolveSourceType(String fileName) {
        if (fileName.endsWith(".csv")) return SourceType.CSV;
        if (fileName.endsWith(".xlsx") || fileName.endsWith(".xls")) return SourceType.EXCEL;
        if (fileName.endsWith(".pdf")) return SourceType.PDF;
        throw new IllegalArgumentException("Підтримуються тільки CSV, XLSX, XLS та PDF.");
    }

    private List<RawFinancialRecord> mapTabularRecords(List<ExtractedRecord> extracted) {
        List<RawFinancialRecord> result = new ArrayList<>();
        int index = 0;
        for (ExtractedRecord record : extracted) {
            Map<String, String> values = new HashMap<>();
            record.data().forEach((key, value) -> values.put(normalizeHeader(key),
                    value == null ? "" : value.toString().trim()));
            RawFinancialRecord raw = toRawRecord(values,
                    record.sourceId() == null ? "row-" + (++index) : record.sourceId());
            result.add(raw);
        }
        return result;
    }

    /**
     * Text PDFs are imported when their extracted text contains a header row and
     * records separated by |, semicolon, or tab. Scanned PDFs need OCR and are
     * deliberately rejected instead of silently importing incorrect values.
     */
    private List<RawFinancialRecord> mapPdfRecords(List<ExtractedRecord> pages) {
        List<String[]> rows = new ArrayList<>();
        String[] headers = null;
        for (ExtractedRecord page : pages) {
            Object rawText = page.data().get("text");
            if (rawText == null) continue;
            for (String line : rawText.toString().split("\\R")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;
                String[] cells = splitPdfLine(trimmed);
                if (cells == null || cells.length < 2) continue;
                if (headers == null && looksLikeHeader(cells)) {
                    headers = cells;
                } else if (headers != null && cells.length == headers.length) {
                    rows.add(cells);
                }
            }
        }
        if (headers == null || rows.isEmpty()) {
            throw new IllegalArgumentException(
                    "PDF розпізнано, але таблицю фінансових операцій не знайдено. " +
                    "Потрібен текстовий PDF із заголовками та рядками, розділеними |, ; або Tab. " +
                    "Скановані PDF потребують OCR."
            );
        }

        List<RawFinancialRecord> result = new ArrayList<>();
        int rowNumber = 0;
        for (String[] row : rows) {
            Map<String, String> values = new HashMap<>();
            for (int i = 0; i < headers.length; i++) {
                values.put(normalizeHeader(headers[i]), row[i].trim());
            }
            result.add(toRawRecord(values, "pdf-row-" + (++rowNumber)));
        }
        return result;
    }

    private String[] splitPdfLine(String line) {
        String delimiter;
        if (line.contains("|")) delimiter = "\\|";
        else if (line.contains(";")) delimiter = ";";
        else if (line.contains("\t")) delimiter = "\\t";
        else return null;
        return Arrays.stream(line.split(delimiter, -1)).map(String::trim).toArray(String[]::new);
    }

    private boolean looksLikeHeader(String[] cells) {
        Set<String> names = new HashSet<>();
        for (String cell : cells) names.add(normalizeHeader(cell));
        return hasAny(names, "amount", "value", "total", "сума", "значення", "дебет", "кредит");
    }

    private RawFinancialRecord toRawRecord(Map<String, String> values, String recordId) {
        String date = first(values, "date", "transactiondate", "transactiondatetime", "postingdate", "valuedate", "operationdate", "датаплатежу", "дата", "датаоперації", "дататранзакції", "дата транзакції");
        String description = first(values, "description", "details", "purpose", "paymentpurpose", "counterparty", "merchant", "name", "опис", "призначення", "деталі", "одержувач", "контрагент", "назва", "memo");
        String amount = first(values, "amount", "value", "total", "debitamount", "creditamount", "сума", "значення", "дебет", "кредит");
        String type = normalizeType(first(values, "type", "transactiontype", "direction", "drcr", "тип", "типоперації", "операція", "напрямок"));
        if (type == null && amount != null) type = amount.trim().startsWith("-") ? "EXPENSE" : "INCOME";
        String currency = normalizeCurrency(first(values, "currency", "currencycode", "ccy", "валюта"));
        if (currency == null) currency = "UAH";
        String category = normalizeCategory(first(values, "category", "категорія", "категория", "тип витрати", "тип доходу", "group", "група"));
        if (category == null) category = "OTHER";
        if (description == null || description.isBlank()) description = "Імпортована фінансова операція";

        // Keep malformed row values for the transformation stage to reject per-row;
        // one bad record must not prevent valid rows in the same file from importing.
        if (date != null && !date.isBlank()) {
            try {
                date = normalizeDate(date);
            } catch (IllegalArgumentException ignored) {
                // FinancialDataTransformer will return a row-level validation error.
            }
        }
        return new RawFinancialRecord(recordId, date, description, amount, type, currency, category);
    }

    private String normalizeHeader(String value) {
        return HEADER_CLEANER.matcher(value == null ? "" : value.toLowerCase(Locale.ROOT)).replaceAll("");
    }

    private String first(Map<String, String> values, String... aliases) {
        for (String alias : aliases) {
            String value = values.get(normalizeHeader(alias));
            if (value != null && !value.isBlank()) return value;
        }
        return null;
    }

    private boolean hasAny(Set<String> values, String... candidates) {
        return Arrays.stream(candidates).anyMatch(candidate -> values.contains(normalizeHeader(candidate)));
    }

    private String normalizeDate(String value) {
        String trimmed = value.trim();
        for (DateTimeFormatter formatter : DATE_FORMATS) {
            try {
                return LocalDate.parse(trimmed, formatter).format(DateTimeFormatter.ofPattern("dd.MM.uuuu"));
            } catch (DateTimeParseException ignored) {
                // Try the next supported date representation.
            }
        }
        throw new IllegalArgumentException("Непідтримуваний формат дати: " + value + ". Використовуй dd.MM.yyyy або yyyy-MM-dd.");
    }

    private String normalizeType(String value) {
        if (value == null) return null;
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ДОХІД", "ДОХОД", "НАДХОДЖЕННЯ", "INCOME", "CREDIT" -> "INCOME";
            case "ВИТРАТА", "ВИТРАТИ", "СПИСАННЯ", "EXPENSE", "DEBIT" -> "EXPENSE";
            default -> normalized;
        };
    }

    private String normalizeCurrency(String value) {
        if (value == null) return null;
        return switch (value.trim().toUpperCase(Locale.ROOT)) {
            case "₴", "ГРН", "ГРИВНЯ", "ГРИВНІ", "UAH" -> "UAH";
            case "$", "USD", "ДОЛАР", "ДОЛАРИ" -> "USD";
            case "€", "EUR", "ЄВРО" -> "EUR";
            default -> value.trim().toUpperCase(Locale.ROOT);
        };
    }

    private String normalizeCategory(String value) {
        if (value == null) return null;
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ОРЕНДА", "RENT" -> "RENT";
            case "ЗАРПЛАТА", "ЗАРПЛАТИ", "SALARY", "PAYROLL" -> "SALARY";
            case "МАРКЕТИНГ", "MARKETING", "РЕКЛАМА" -> "MARKETING";
            default -> normalized.replaceAll("\\s+", "_");
        };
    }

    private String safeFileName(String name) {
        String normalized = name.replace('\\', '/');
        return normalized.substring(normalized.lastIndexOf('/') + 1).replaceAll("[^\\p{L}\\p{N}._-]", "_");
    }

    public record ImportResponse(
            String fileName,
            String sourceType,
            String jobId,
            String status,
            int totalRecords,
            int extractedRecords,
            int transformedRecords,
            int loadedRecords,
            int skippedRecords,
            int failedRecords,
            long durationMillis,
            List<String> errors
    ) {
        static ImportResponse from(ETLJobResult result, String fileName, SourceType sourceType) {
            return new ImportResponse(fileName, sourceType.name(), result.jobId(), result.status(),
                    result.totalRecords(), result.extractedRecords(), result.transformedRecords(),
                    result.loadedRecords(), result.skippedRecords(), result.failedRecords(),
                    result.durationMillis(), result.errors());
        }
    }
}
