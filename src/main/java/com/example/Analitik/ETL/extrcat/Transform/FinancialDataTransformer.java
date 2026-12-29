
package com.example.Analitik.ETL.extrcat.Transform;

import com.example.Analitik.entity.Type.CurrencyType;
import com.example.Analitik.entity.Type.TransactionType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Component
public class FinancialDataTransformer
        implements DataTransformer<RawFinancialRecord, TransformedRecord> {

    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("dd-MM-uuuu").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("d.M.uuuu").withResolverStyle(ResolverStyle.STRICT)
    );

    @Override
    public TransformedRecord transform(RawFinancialRecord raw) {

        if (raw == null) {
            throw new IllegalArgumentException(
                    "Raw financial record cannot be null"
            );
        }

        validateRecord(raw);

        return new TransformedRecord(
                UUID.randomUUID(),
                normalizeText(raw.recordId()),
                normalizeDate(raw.date()),
                normalizeText(raw.description()),
                normalizeAmount(raw.amount()),
                normalizeTransactionType(raw.type()),
                normalizeCurrency(raw.currency()),
                normalizeCategory(raw.category())
        );
    }

    public String normalizeText(String text) {

        if (text == null) {
            return null;
        }

        String normalized = Normalizer.normalize(
                text,
                Normalizer.Form.NFC
        );

        normalized = normalized.replaceAll(
                "[\\p{Cc}&&[^\\r\\n\\t]]", ""
        );

        normalized = normalized.replaceAll("\\s+", " ").trim();

        return normalized.isEmpty() ? null : normalized;
    }

    public LocalDate normalizeDate(String date) {

        String value = normalizeText(date);

        if (value == null) {
            throw new IllegalArgumentException(
                    "Date cannot be empty"
            );
        }

        for (DateTimeFormatter formatter : DATE_FORMATTERS) {
            try {
                return LocalDate.parse(value, formatter);
            } catch (DateTimeParseException ignored) {
                // Try another common bank/export date format.
            }
        }
        throw new IllegalArgumentException("Unsupported transaction date: " + value);
    }

    public BigDecimal normalizeAmount(String amount) {

        String value = normalizeText(amount);

        if (value == null) {
            throw new IllegalArgumentException(
                    "Amount cannot be empty"
            );
        }

        value = value.replaceAll("\\s+", "")
                .replace("₴", "")
                .replace("$", "")
                .replace("€", "");

        // Determine the decimal separator.
        int comma = value.lastIndexOf(',');
        int dot = value.lastIndexOf('.');

        if (comma >= 0 && dot >= 0) {
            if (comma > dot) {
                value = value.replace(".", "")
                        .replace(',', '.');
            } else {
                value = value.replace(",", "");
            }
        } else if (comma >= 0) {
            value = value.replace(',', '.');
        }

        if (!value.matches("-?\\d+(\\.\\d+)?")) {
            throw new IllegalArgumentException(
                    "Invalid financial amount: " + amount
            );
        }

        try {
            return new BigDecimal(value).abs();
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Cannot parse amount: " + amount, e
            );
        }
    }

    public CurrencyType normalizeCurrency(String currency) {

        String value = normalizeText(currency);

        if (value == null) {
            // The importer uses UAH when the source file does not specify a currency.
            return CurrencyType.UAH;
        }

        value = value.toUpperCase(Locale.ROOT);

        if (value.equals("₴") || value.equals("ГРН")) {
            value = "UAH";
        }

        try {
            return CurrencyType.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Unsupported currency: " + currency,
                    e
            );
        }
    }

    public TransactionType normalizeTransactionType(String type) {

        String value = normalizeText(type);

        if (value == null) {
            return TransactionType.INCOME;
        }

        value = value.toUpperCase(Locale.ROOT);

        try {
            return TransactionType.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Unsupported transaction type: " + type,
                    e
            );
        }
    }

    public String normalizeCategory(String category) {

        String value = normalizeText(category);

        if (value == null) {
            return "OTHER";
        }

        String normalized = value.toUpperCase(Locale.ROOT)
                .replaceAll("\\s+", "_");
        try {
            com.example.Analitik.entity.Type.categoryType.valueOf(normalized);
            return normalized;
        } catch (IllegalArgumentException ignored) {
            return "OTHER";
        }
    }

    public void validateRecord(RawFinancialRecord raw) {

        if (normalizeText(raw.recordId()) == null) {
            throw new IllegalArgumentException(
                    "Record ID cannot be empty"
            );
        }

        if (normalizeText(raw.date()) == null) {
            throw new IllegalArgumentException(
                    "Date cannot be empty"
            );
        }

        if (normalizeText(raw.amount()) == null) {
            throw new IllegalArgumentException(
                    "Amount cannot be empty"
            );
        }
    }
}
