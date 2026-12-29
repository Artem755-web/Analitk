package com.example.Analitik.ETL;

import com.example.Analitik.ETL.extrcat.Transform.FinancialDataTransformer;
import com.example.Analitik.ETL.extrcat.Transform.RawFinancialRecord;
import com.example.Analitik.ETL.extrcat.Transform.TransformedRecord;
import com.example.Analitik.entity.Type.CurrencyType;
import com.example.Analitik.entity.Type.TransactionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class FinancialDataTransformerTest {

    private final FinancialDataTransformer transformer = new FinancialDataTransformer();

    @Test
    void transformsFinancialRecordAndNormalizesAmount() {
        RawFinancialRecord raw = new RawFinancialRecord(
                "row-1", "21.12.2026", "Sale", "1,234.50",
                "income", "usd", "marketing"
        );

        TransformedRecord result = transformer.transform(raw);

        assertEquals(LocalDate.of(2026, 12, 21), result.date());
        assertEquals(new BigDecimal("1234.50"), result.amount());
        assertEquals(TransactionType.INCOME, result.type());
        assertEquals(CurrencyType.USD, result.currency());
        assertEquals("MARKETING", result.category());
    }

    @Test
    void acceptsCommaAsDecimalSeparator() {
        assertEquals(new BigDecimal("1250.75"), transformer.normalizeAmount("1 250,75 ₴"));
    }

    @Test
    void rejectsUnsupportedCurrency() {
        assertThrows(IllegalArgumentException.class,
                () -> transformer.normalizeCurrency("GBP"));
    }

    @Test
    void rejectsInvalidDate() {
        assertThrows(IllegalArgumentException.class,
                () -> transformer.normalizeDate("31.02.2026"));
    }
}
