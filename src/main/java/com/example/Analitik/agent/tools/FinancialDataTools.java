package com.example.Analitik.agent.tools;

import com.example.Analitik.dto.FinancialReportRequest;
import com.example.Analitik.dto.FinancialReportResponse;
import com.example.Analitik.entity.Transaction;
import com.example.Analitik.entity.Type.categoryType;
import com.example.Analitik.repository.TransactionRepository;
import com.example.Analitik.service.FinancialReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class FinancialDataTools {

    private final FinancialReportService financialReportService;
    private final TransactionRepository transactionRepository;

    @Tool(description = """
            Retrieves the financial report for the authenticated company
            for the specified reporting period.
            Use this tool when the user asks about company income,
            expenses, profit or financial performance.
            """)
    public FinancialReportResponse getFinancialReport(
            @ToolParam(description = "Reporting period requested by the user")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);
        LocalDateTime[] dates = resolvePeriod(period);

        FinancialReportRequest request = new FinancialReportRequest();
        request.setPeriod(period);
        request.setCreatedAt(dates[0]);
        request.setEndDate(dates[1]);

        return financialReportService.generateReport(companyId, request);
    }

    @Tool(description = """
            Retrieves the company's total revenue for the specified period.
            Use this when the user asks how much the company earned.
            """)
    public BigDecimal getTotalIncome(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);
        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions =
                getTransactions(companyId, dates);

        return financialReportService.calculateTotalIncome(transactions);
    }

    @Tool(description = """
            Retrieves the company's total expenses for the specified period.
            Use this when the user asks how much the company spent.
            """)
    public BigDecimal getTotalExpenses(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);
        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions =
                getTransactions(companyId, dates);

        return financialReportService.calculateTotalExpenses(transactions);
    }

    @Tool(description = """
            Calculates the company's net profit for the specified period.
            Net profit is calculated as total income minus total expenses.
            """)
    public BigDecimal getNetProfit(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);
        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions =
                getTransactions(companyId, dates);

        BigDecimal income =
                financialReportService.calculateTotalIncome(transactions);

        BigDecimal expenses =
                financialReportService.calculateTotalExpenses(transactions);

        return financialReportService.calculateNetProfit(income, expenses);
    }

    @Tool(description = """
            Retrieves financial expense statistics grouped by category.
            Use this when the user asks where the company spends its money.
            """)
    public Map<categoryType, BigDecimal> getCategoryStatistics(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);
        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions =
                getTransactions(companyId, dates);

        return financialReportService.getCategoryStatistics(transactions);
    }

    private Long getCompanyId(ToolContext context) {

        if (context == null || context.getContext() == null) {
            throw new IllegalArgumentException("Tool context is missing");
        }

        Object companyIdValue =
                context.getContext().get("companyId");

        if (companyIdValue == null) {
            throw new IllegalArgumentException("Company ID is missing");
        }

        return Long.valueOf(companyIdValue.toString());
    }

    private List<Transaction> getTransactions(
            Long companyId,
            LocalDateTime[] dates
    ) {

        return transactionRepository.findByCompany_IdAndTransactionDateBetween(
                companyId,
                dates[0].toLocalDate(),
                dates[1].toLocalDate()
        );
    }

    private LocalDateTime[] resolvePeriod(String period) {

        if (period == null || period.isBlank()) {
            throw new IllegalArgumentException("Reporting period is required");
        }

        LocalDate today = LocalDate.now();
        LocalDate start;
        LocalDate end;

        switch (period.trim().toLowerCase()) {

            case "today", "сьогодні" -> {
                start = today;
                end = today;
            }

            case "yesterday", "вчора" -> {
                start = today.minusDays(1);
                end = start;
            }

            case "this week", "this_week", "цей тиждень" -> {
                start = today.with(
                        java.time.DayOfWeek.MONDAY
                );
                end = today;
            }

            case "this month", "this_month", "цей місяць" -> {
                start = today.withDayOfMonth(1);
                end = today;
            }

            case "last month", "last_month", "минулий місяць" -> {
                start = today.minusMonths(1).withDayOfMonth(1);
                end = today.withDayOfMonth(1).minusDays(1);
            }

            case "this year", "this_year", "цей рік" -> {
                start = today.withDayOfYear(1);
                end = today;
            }

            case "last 7 days", "останні 7 днів" -> {
                start = today.minusDays(6);
                end = today;
            }

            case "last 30 days", "останні 30 днів" -> {
                start = today.minusDays(29);
                end = today;
            }

            default -> {
                String[] parts = period.trim().split("\\s+to\\s+|\\s+до\\s+");

                if (parts.length != 2) {
                    throw new IllegalArgumentException(
                            "Unsupported reporting period: " + period
                    );
                }

                start = LocalDate.parse(parts[0].trim());
                end = LocalDate.parse(parts[1].trim());
            }
        }

        if (start.isAfter(end)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date"
            );
        }

        return new LocalDateTime[]{
                start.atStartOfDay(),
                end.atTime(LocalTime.MAX)
        };
    }
}