
package com.example.Analitik.agent.tools;

import com.example.Analitik.entity.Category;
import com.example.Analitik.entity.Transaction;
import com.example.Analitik.entity.Type.TransactionType;
import com.example.Analitik.repository.TransactionRepository;
import com.example.Analitik.service.FinancialReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class AnalysisTools {

    private final FinancialReportService financialReportService;
    private final TransactionRepository transactionRepository;

    // --------------------------------------------------
    // 1. COMPANY CONTEXT
    // --------------------------------------------------

    private Long getCompanyId(ToolContext context) {

        if (context == null || context.getContext() == null) {
            throw new IllegalArgumentException("Tool context is missing");
        }

        Object companyIdValue = context.getContext().get("companyId");

        if (companyIdValue == null) {
            throw new IllegalArgumentException("Company ID is missing");
        }

        return Long.valueOf(companyIdValue.toString());
    }

    // --------------------------------------------------
    // 2. TRANSACTION RETRIEVAL
    // --------------------------------------------------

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

    // --------------------------------------------------
    // 3. PERIOD RESOLUTION
    // --------------------------------------------------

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
                start = today.with(DayOfWeek.MONDAY);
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

    // --------------------------------------------------
    // 4. FINANCIAL CALCULATIONS
    // --------------------------------------------------

    private BigDecimal calculateIncome(List<Transaction> transactions) {
        return financialReportService.calculateTotalIncome(transactions);
    }

    private BigDecimal calculateExpenses(List<Transaction> transactions) {
        return financialReportService.calculateTotalExpenses(transactions);
    }

    private BigDecimal calculateProfit(
            BigDecimal income,
            BigDecimal expenses
    ) {
        return financialReportService.calculateNetProfit(income, expenses);
    }

    private BigDecimal calculateMargin(
            BigDecimal profit,
            BigDecimal income
    ) {

        if (income == null || income.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }

        return financialReportService.calculateProfitMargin(profit, income);
    }

    private BigDecimal percentageChange(
            BigDecimal current,
            BigDecimal previous
    ) {

        return financialReportService.calculatePercentageChange(
                current,
                previous
        );
    }

    private String formatMoney(BigDecimal amount) {

        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String formatPercentage(BigDecimal percentage) {

        if (percentage == null) {
            return "Неможливо розрахувати відсоткову зміну";
        }

        return percentage.setScale(2, RoundingMode.HALF_UP) + "%";
    }

    private String changeDescription(
            BigDecimal current,
            BigDecimal previous
    ) {

        BigDecimal difference = current.subtract(previous);

        if (difference.compareTo(BigDecimal.ZERO) > 0) {
            return "Зростання на " + formatMoney(difference);
        }

        if (difference.compareTo(BigDecimal.ZERO) < 0) {
            return "Зменшення на " + formatMoney(difference.abs());
        }

        return "Без змін";
    }

    // --------------------------------------------------
    // 5. PREVIOUS PERIOD
    // --------------------------------------------------

    private LocalDateTime[] getPreviousPeriod(LocalDateTime[] dates) {

        LocalDate start = dates[0].toLocalDate();
        LocalDate end = dates[1].toLocalDate();

        long days = ChronoUnit.DAYS.between(start, end) + 1;

        LocalDate previousEnd = start.minusDays(1);
        LocalDate previousStart = previousEnd.minusDays(days - 1);

        return new LocalDateTime[]{
                previousStart.atStartOfDay(),
                previousEnd.atTime(LocalTime.MAX)
        };
    }

    // --------------------------------------------------
    // 6. FINANCIAL CATEGORY ANALYSIS
    // --------------------------------------------------

    private String getCategoryName(Category category) {

        if (category == null || category.getType() == null) {
            return "Без категорії";
        }

        return category.getType().name();
    }

    private Map<Category, BigDecimal> getExpenseCategories(
            List<Transaction> transactions
    ) {

        return financialReportService.groupExpensesByCategory(transactions);
    }

    private Map<Category, BigDecimal> getIncomeCategories(
            List<Transaction> transactions
    ) {

        return financialReportService.groupIncomeByCategory(transactions);
    }

    // ==================================================
    // 1. ANALYZE PROFITABILITY
    // ==================================================

    @Tool(
            name = "analyzeProfitability",
            description = """
                    Analyzes company profitability for the specified period.
                    Calculates total revenue, expenses, net profit and profit margin.
                    Compares profitability with the previous equivalent period.
                    Use when the user asks about profitability, net profit,
                    profit margin or financial performance.
                    """
    )
    public String analyzeProfitability(
            @ToolParam(description = "Reporting period, for example this month, last month, today or 2026-01-01 to 2026-01-31")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);

        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions = getTransactions(companyId, dates);

        BigDecimal income = calculateIncome(transactions);
        BigDecimal expenses = calculateExpenses(transactions);
        BigDecimal profit = calculateProfit(income, expenses);
        BigDecimal margin = calculateMargin(profit, income);

        LocalDateTime[] previousDates = getPreviousPeriod(dates);

        List<Transaction> previousTransactions =
                getTransactions(companyId, previousDates);

        BigDecimal previousIncome = calculateIncome(previousTransactions);
        BigDecimal previousExpenses = calculateExpenses(previousTransactions);

        BigDecimal previousProfit =
                calculateProfit(previousIncome, previousExpenses);

        BigDecimal profitChange =
                percentageChange(profit, previousProfit);

        return """
                PROFITABILITY ANALYSIS

                Reporting period: %s to %s

                Total revenue: %s
                Total expenses: %s
                Net profit: %s
                Profit margin: %s

                Previous period net profit: %s
                Profit change: %s
                Profit percentage change: %s

                Number of transactions: %d

                Financial result: %s
                """.formatted(
                dates[0].toLocalDate(),
                dates[1].toLocalDate(),
                formatMoney(income),
                formatMoney(expenses),
                formatMoney(profit),
                formatPercentage(margin),
                formatMoney(previousProfit),
                changeDescription(profit, previousProfit),
                formatPercentage(profitChange),
                transactions.size(),
                profit.compareTo(BigDecimal.ZERO) > 0
                        ? "The company is profitable"
                        : profit.compareTo(BigDecimal.ZERO) < 0
                        ? "The company operates at a loss"
                        : "The company has no net profit"
        );
    }

    // ==================================================
    // 2. ANALYZE EXPENSES
    // ==================================================

    @Tool(
            name = "analyzeExpenses",
            description = """
                    Analyzes company expenses for the specified period.
                    Identifies the largest expense categories, expense structure,
                    unusually high spending and expense growth compared
                    with the previous equivalent period.
                    Use when the user asks where the company spends money.
                    """
    )
    public String analyzeExpenses(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);

        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions = getTransactions(companyId, dates);

        BigDecimal totalExpenses = calculateExpenses(transactions);

        Map<Category, BigDecimal> categories =
                getExpenseCategories(transactions);

        LocalDateTime[] previousDates = getPreviousPeriod(dates);

        List<Transaction> previousTransactions =
                getTransactions(companyId, previousDates);

        BigDecimal previousExpenses = calculateExpenses(previousTransactions);

        BigDecimal expenseChange =
                percentageChange(totalExpenses, previousExpenses);

        StringBuilder result = new StringBuilder();

        result.append("EXPENSE ANALYSIS\n\n");

        result.append("Total expenses: ")
                .append(formatMoney(totalExpenses))
                .append("\n");

        result.append("Previous period expenses: ")
                .append(formatMoney(previousExpenses))
                .append("\n");

        result.append("Expense change: ")
                .append(changeDescription(totalExpenses, previousExpenses))
                .append("\n");

        result.append("Expense percentage change: ")
                .append(formatPercentage(expenseChange))
                .append("\n\n");

        result.append("EXPENSE STRUCTURE:\n");

        if (categories.isEmpty()) {
            result.append("No expense categories found.\n");
        } else {

            categories.entrySet()
                    .stream()
                    .sorted(Map.Entry.<Category, BigDecimal>comparingByValue()
                            .reversed())
                    .forEach(entry -> {

                        BigDecimal percentage = BigDecimal.ZERO;

                        if (totalExpenses.compareTo(BigDecimal.ZERO) > 0) {

                            percentage = entry.getValue()
                                    .multiply(BigDecimal.valueOf(100))
                                    .divide(totalExpenses, 2, RoundingMode.HALF_UP);
                        }

                        result.append("- ")
                                .append(getCategoryName(entry.getKey()))
                                .append(": ")
                                .append(formatMoney(entry.getValue()))
                                .append(" (")
                                .append(formatPercentage(percentage))
                                .append(" of total expenses)\n");
                    });
        }

        result.append("\nANALYSIS:\n");

        if (totalExpenses.compareTo(BigDecimal.ZERO) == 0) {

            result.append("No expenses were recorded during this period.");

        } else {

            Map.Entry<Category, BigDecimal> largestCategory =
                    categories.entrySet()
                            .stream()
                            .max(Map.Entry.comparingByValue())
                            .orElse(null);

            if (largestCategory != null) {

                result.append("Largest expense category: ")
                        .append(getCategoryName(largestCategory.getKey()))
                        .append(" (")
                        .append(formatMoney(largestCategory.getValue()))
                        .append(").\n");
            }

            if (expenseChange != null
                    && expenseChange.compareTo(BigDecimal.ZERO) > 0) {

                result.append("Expenses increased compared with the previous period.\n");

            } else if (expenseChange != null) {

                result.append("Expenses did not increase compared with the previous period.\n");
            }

            result.append(
                    "Potential excessive spending should be evaluated against company budgets and historical norms."
            );
        }

        return result.toString();
    }

    // ==================================================
    // 3. ANALYZE REVENUE
    // ==================================================

    @Tool(
            name = "analyzeRevenue",
            description = """
                    Analyzes company revenue for the specified period.
                    Evaluates revenue dynamics, income sources,
                    revenue growth or decline and income concentration.
                    Use when the user asks about revenue or income sources.
                    """
    )
    public String analyzeRevenue(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);

        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions = getTransactions(companyId, dates);

        BigDecimal income = calculateIncome(transactions);

        Map<Category, BigDecimal> incomeCategories =
                getIncomeCategories(transactions);

        LocalDateTime[] previousDates = getPreviousPeriod(dates);

        List<Transaction> previousTransactions =
                getTransactions(companyId, previousDates);

        BigDecimal previousIncome = calculateIncome(previousTransactions);

        BigDecimal revenueChange =
                percentageChange(income, previousIncome);

        StringBuilder result = new StringBuilder();

        result.append("REVENUE ANALYSIS\n\n");

        result.append("Total revenue: ")
                .append(formatMoney(income))
                .append("\n");

        result.append("Previous period revenue: ")
                .append(formatMoney(previousIncome))
                .append("\n");

        result.append("Revenue change: ")
                .append(changeDescription(income, previousIncome))
                .append("\n");

        result.append("Revenue percentage change: ")
                .append(formatPercentage(revenueChange))
                .append("\n\n");

        result.append("REVENUE SOURCES:\n");

        if (incomeCategories.isEmpty()) {

            result.append("No revenue sources found.\n");

        } else {

            incomeCategories.entrySet()
                    .stream()
                    .sorted(Map.Entry.<Category, BigDecimal>comparingByValue()
                            .reversed())
                    .forEach(entry -> {

                        BigDecimal percentage = BigDecimal.ZERO;

                        if (income.compareTo(BigDecimal.ZERO) > 0) {

                            percentage = entry.getValue()
                                    .multiply(BigDecimal.valueOf(100))
                                    .divide(income, 2, RoundingMode.HALF_UP);
                        }

                        result.append("- ")
                                .append(getCategoryName(entry.getKey()))
                                .append(": ")
                                .append(formatMoney(entry.getValue()))
                                .append(" (")
                                .append(formatPercentage(percentage))
                                .append(")\n");
                    });
        }

        result.append("\nREVENUE EVALUATION:\n");

        if (revenueChange == null) {

            result.append(
                    "Revenue growth cannot be calculated because previous period revenue is zero."
            );

        } else if (revenueChange.compareTo(BigDecimal.ZERO) > 0) {

            result.append("Revenue is growing.");

        } else if (revenueChange.compareTo(BigDecimal.ZERO) < 0) {

            result.append("Revenue is declining.");

        } else {

            result.append("Revenue remains unchanged.");
        }

        return result.toString();
    }

    // ==================================================
    // 4. ANALYZE CASH FLOW
    // ==================================================

    @Tool(
            name = "analyzeCashFlow",
            description = """
                    Analyzes the company's recorded cash inflows and outflows.
                    Calculates total incoming money, outgoing money
                    and net cash flow proxy for the selected period.
                    Identifies periods with negative net cash flow.
                    Use when the user asks about cash flow or liquidity.
                    """
    )
    public String analyzeCashFlow(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);

        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions = getTransactions(companyId, dates);

        BigDecimal inflows = calculateIncome(transactions);

        BigDecimal outflows = calculateExpenses(transactions);

        BigDecimal netCashFlow = inflows.subtract(outflows);

        long incomeCount = transactions.stream()
                .filter(t -> t.getType() == TransactionType.INCOME)
                .count();

        long expenseCount = transactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .count();

        String liquidityAssessment;

        if (netCashFlow.compareTo(BigDecimal.ZERO) < 0) {

            liquidityAssessment =
                    "Negative net cash flow. Outflows exceed recorded inflows.";

        } else if (netCashFlow.compareTo(BigDecimal.ZERO) == 0) {

            liquidityAssessment =
                    "Cash inflows equal recorded outflows.";

        } else {

            liquidityAssessment =
                    "Positive net cash flow. Recorded inflows exceed outflows.";
        }

        return """
                CASH FLOW ANALYSIS

                Period: %s to %s

                Total cash inflows: %s
                Total cash outflows: %s
                Net cash flow: %s

                Income transactions: %d
                Expense transactions: %d

                Assessment:
                %s

                Important:
                This calculation uses recorded income and expense transactions.
                Actual liquidity and available cash balances cannot be confirmed
                without opening balances, account balances and payment obligations.
                """.formatted(
                dates[0].toLocalDate(),
                dates[1].toLocalDate(),
                formatMoney(inflows),
                formatMoney(outflows),
                formatMoney(netCashFlow),
                incomeCount,
                expenseCount,
                liquidityAssessment
        );
    }

    // ==================================================
    // 5. ANALYZE FINANCIAL TRENDS
    // ==================================================

    @Tool(
            name = "analyzeFinancialTrends",
            description = """
                    Identifies financial trends by comparing the selected period
                    with the previous period of the same length.
                    Evaluates revenue growth, expense growth, profit changes
                    and the general direction of financial performance.
                    Use when the user asks about financial trends or dynamics.
                    """
    )
    public String analyzeFinancialTrends(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);

        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> currentTransactions =
                getTransactions(companyId, dates);

        LocalDateTime[] previousDates = getPreviousPeriod(dates);

        List<Transaction> previousTransactions =
                getTransactions(companyId, previousDates);

        BigDecimal currentIncome = calculateIncome(currentTransactions);
        BigDecimal currentExpenses = calculateExpenses(currentTransactions);

        BigDecimal previousIncome = calculateIncome(previousTransactions);
        BigDecimal previousExpenses = calculateExpenses(previousTransactions);

        BigDecimal currentProfit =
                calculateProfit(currentIncome, currentExpenses);

        BigDecimal previousProfit =
                calculateProfit(previousIncome, previousExpenses);

        BigDecimal incomeChange =
                percentageChange(currentIncome, previousIncome);

        BigDecimal expensesChange =
                percentageChange(currentExpenses, previousExpenses);

        BigDecimal profitChange =
                percentageChange(currentProfit, previousProfit);

        return """
                FINANCIAL TRENDS ANALYSIS

                CURRENT PERIOD:
                Revenue: %s
                Expenses: %s
                Net profit: %s

                PREVIOUS PERIOD:
                Revenue: %s
                Expenses: %s
                Net profit: %s

                TRENDS:

                Revenue change: %s
                Revenue growth: %s

                Expense change: %s
                Expense growth: %s

                Profit change: %s
                Profit growth: %s

                GENERAL EVALUATION:
                %s
                """.formatted(
                formatMoney(currentIncome),
                formatMoney(currentExpenses),
                formatMoney(currentProfit),

                formatMoney(previousIncome),
                formatMoney(previousExpenses),
                formatMoney(previousProfit),

                changeDescription(currentIncome, previousIncome),
                formatPercentage(incomeChange),

                changeDescription(currentExpenses, previousExpenses),
                formatPercentage(expensesChange),

                changeDescription(currentProfit, previousProfit),
                formatPercentage(profitChange),

                currentProfit.compareTo(previousProfit) > 0
                        ? "Profitability is improving."
                        : currentProfit.compareTo(previousProfit) < 0
                        ? "Profitability is deteriorating."
                        : "Profitability remains unchanged."
        );
    }

    // ==================================================
    // 6. DETECT FINANCIAL ANOMALIES
    // ==================================================

    @Tool(
            name = "detectAnomalies",
            description = """
                    Detects potentially unusual financial transactions.
                    Identifies transactions whose amounts are significantly
                    higher than the average transaction amount in the selected period.
                    Also identifies unusually high individual expenses.
                    Use when the user asks about suspicious or unusual transactions.
                    """
    )
    public String detectAnomalies(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);

        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions = getTransactions(companyId, dates);

        if (transactions.isEmpty()) {
            return "ANOMALY DETECTION\n\nNo transactions found for this period.";
        }

        BigDecimal totalAmount = transactions.stream()
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal averageAmount = totalAmount.divide(
                BigDecimal.valueOf(transactions.size()),
                2,
                RoundingMode.HALF_UP
        );

        BigDecimal anomalyThreshold =
                averageAmount.multiply(BigDecimal.valueOf(3));

        List<Transaction> anomalies = transactions.stream()
                .filter(transaction ->
                        transaction.getAmount().compareTo(anomalyThreshold) > 0)
                .sorted(Comparator.comparing(Transaction::getAmount).reversed())
                .toList();

        StringBuilder result = new StringBuilder();

        result.append("FINANCIAL ANOMALY DETECTION\n\n");

        result.append("Transactions analyzed: ")
                .append(transactions.size())
                .append("\n");

        result.append("Average transaction amount: ")
                .append(formatMoney(averageAmount))
                .append("\n");

        result.append("Anomaly detection threshold: ")
                .append(formatMoney(anomalyThreshold))
                .append("\n\n");

        if (anomalies.isEmpty()) {

            result.append("No transactions exceeded the anomaly threshold.");

        } else {

            result.append("POTENTIAL ANOMALIES:\n");

            for (Transaction transaction : anomalies) {

                result.append("\nTransaction amount: ")
                        .append(formatMoney(transaction.getAmount()));

                result.append("\nType: ")
                        .append(transaction.getType());

                result.append("\nCategory: ")
                        .append(getCategoryName(transaction.getCategory()));

                result.append("\nDate: ")
                        .append(transaction.getTransactionDate());

                result.append("\n");
            }

            result.append("\nTotal potential anomalies: ")
                    .append(anomalies.size());

            result.append(
                    "\nThese transactions require manual verification. " +
                            "A high amount alone does not prove fraudulent activity."
            );
        }

        return result.toString();
    }

    // ==================================================
    // 7. ANALYZE FINANCIAL RISKS
    // ==================================================

    @Tool(
            name = "analyzeFinancialRisks",
            description = """
                    Evaluates potential financial risks for the company.
                    Detects operating losses, low profit margins,
                    high expense levels and excessive dependence
                    on a single revenue category.
                    Use when the user asks about financial risks.
                    """
    )
    public String analyzeFinancialRisks(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);

        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions = getTransactions(companyId, dates);

        BigDecimal income = calculateIncome(transactions);
        BigDecimal expenses = calculateExpenses(transactions);

        BigDecimal profit = calculateProfit(income, expenses);
        BigDecimal margin = calculateMargin(profit, income);

        Map<Category, BigDecimal> incomeCategories =
                getIncomeCategories(transactions);

        StringBuilder risks = new StringBuilder();

        int riskCount = 0;

        if (profit.compareTo(BigDecimal.ZERO) < 0) {

            risks.append("- LOSS RISK: Expenses exceed revenue.\n");
            riskCount++;
        }

        if (margin.compareTo(BigDecimal.ZERO) < 0) {

            risks.append("- NEGATIVE PROFIT MARGIN: The company is operating at a loss.\n");
            riskCount++;

        } else if (income.compareTo(BigDecimal.ZERO) > 0
                && margin.compareTo(BigDecimal.valueOf(5)) < 0) {

            risks.append("- LOW PROFIT MARGIN: Profit margin is below 5%.\n");
            riskCount++;
        }

        if (expenses.compareTo(income) > 0) {

            risks.append("- HIGH EXPENSE LEVEL: Expenses exceed income.\n");
            riskCount++;
        }

        if (income.compareTo(BigDecimal.ZERO) > 0
                && !incomeCategories.isEmpty()) {

            BigDecimal largestIncome = incomeCategories.values()
                    .stream()
                    .max(BigDecimal::compareTo)
                    .orElse(BigDecimal.ZERO);

            BigDecimal concentration = largestIncome
                    .multiply(BigDecimal.valueOf(100))
                    .divide(income, 2, RoundingMode.HALF_UP);

            if (concentration.compareTo(BigDecimal.valueOf(70)) >= 0) {

                risks.append(
                        "- REVENUE CONCENTRATION RISK: More than 70% of revenue comes from one category.\n"
                );

                riskCount++;
            }
        }

        if (transactions.isEmpty()) {

            risks.append("- DATA RISK: No transactions are available for analysis.\n");
            riskCount++;
        }

        return """
                FINANCIAL RISK ANALYSIS

                Revenue: %s
                Expenses: %s
                Net profit: %s
                Profit margin: %s

                Potential risks detected: %d

                RISK DETAILS:

                %s

                %s

                Note:
                Liquidity, debt and payment default risks cannot be fully
                evaluated without cash balances, liabilities and payment schedules.
                """.formatted(
                formatMoney(income),
                formatMoney(expenses),
                formatMoney(profit),
                formatPercentage(margin),
                riskCount,
                riskCount > 0 ? risks : "No risks detected by the available indicators.",
                riskCount > 0
                        ? "The identified risks should be reviewed."
                        : "The available indicators do not show critical financial risks."
        );
    }

    // ==================================================
    // 8. COMPARE FINANCIAL PERFORMANCE
    // ==================================================

    @Tool(
            name = "compareFinancialPerformance",
            description = """
                    Compares financial performance between the selected period
                    and the previous period of the same length.
                    Compares revenue, expenses, net profit and profit margin.
                    Use when the user asks to compare financial results.
                    """
    )
    public String compareFinancialPerformance(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);

        LocalDateTime[] dates = resolvePeriod(period);

        LocalDateTime[] previousDates = getPreviousPeriod(dates);

        List<Transaction> currentTransactions =
                getTransactions(companyId, dates);

        List<Transaction> previousTransactions =
                getTransactions(companyId, previousDates);

        BigDecimal currentIncome = calculateIncome(currentTransactions);
        BigDecimal currentExpenses = calculateExpenses(currentTransactions);

        BigDecimal previousIncome = calculateIncome(previousTransactions);
        BigDecimal previousExpenses = calculateExpenses(previousTransactions);

        BigDecimal currentProfit =
                calculateProfit(currentIncome, currentExpenses);

        BigDecimal previousProfit =
                calculateProfit(previousIncome, previousExpenses);

        BigDecimal currentMargin =
                calculateMargin(currentProfit, currentIncome);

        BigDecimal previousMargin =
                calculateMargin(previousProfit, previousIncome);

        return """
                FINANCIAL PERFORMANCE COMPARISON

                CURRENT PERIOD: %s - %s

                Revenue: %s
                Expenses: %s
                Net profit: %s
                Profit margin: %s

                PREVIOUS PERIOD: %s - %s

                Revenue: %s
                Expenses: %s
                Net profit: %s
                Profit margin: %s

                PERFORMANCE DIFFERENCES:

                Revenue difference: %s
                Revenue change: %s

                Expense difference: %s
                Expense change: %s

                Profit difference: %s
                Profit change: %s

                Profit margin difference: %s percentage points
                """.formatted(
                dates[0].toLocalDate(),
                dates[1].toLocalDate(),

                formatMoney(currentIncome),
                formatMoney(currentExpenses),
                formatMoney(currentProfit),
                formatPercentage(currentMargin),

                previousDates[0].toLocalDate(),
                previousDates[1].toLocalDate(),

                formatMoney(previousIncome),
                formatMoney(previousExpenses),
                formatMoney(previousProfit),
                formatPercentage(previousMargin),

                formatMoney(currentIncome.subtract(previousIncome)),
                formatPercentage(percentageChange(currentIncome, previousIncome)),

                formatMoney(currentExpenses.subtract(previousExpenses)),
                formatPercentage(percentageChange(currentExpenses, previousExpenses)),

                formatMoney(currentProfit.subtract(previousProfit)),
                formatPercentage(percentageChange(currentProfit, previousProfit)),

                formatMoney(currentMargin.subtract(previousMargin))
        );
    }

    // ==================================================
    // 9. EVALUATE FINANCIAL HEALTH
    // ==================================================

    @Tool(
            name = "evaluateFinancialHealth",
            description = """
                    Evaluates the overall financial condition of the company.
                    Uses revenue, expenses, net profit, profit margin
                    and revenue concentration to produce a heuristic assessment.
                    Use when the user asks whether the company is financially healthy.
                    """
    )
    public String evaluateFinancialHealth(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);

        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions = getTransactions(companyId, dates);

        if (transactions.isEmpty()) {
            return "FINANCIAL HEALTH EVALUATION\n\nInsufficient financial data to evaluate the company.";
        }

        BigDecimal income = calculateIncome(transactions);
        BigDecimal expenses = calculateExpenses(transactions);

        BigDecimal profit = calculateProfit(income, expenses);
        BigDecimal margin = calculateMargin(profit, income);

        Map<Category, BigDecimal> incomeCategories =
                getIncomeCategories(transactions);

        int score = 0;

        StringBuilder evaluation = new StringBuilder();

        if (profit.compareTo(BigDecimal.ZERO) > 0) {

            score += 30;
            evaluation.append("- Positive net profit.\n");

        } else {

            evaluation.append("- The company is not generating positive net profit.\n");
        }

        if (margin.compareTo(BigDecimal.valueOf(15)) >= 0) {

            score += 25;
            evaluation.append("- Healthy profit margin.\n");

        } else if (margin.compareTo(BigDecimal.valueOf(5)) >= 0) {

            score += 15;
            evaluation.append("- Moderate profit margin.\n");

        } else {

            evaluation.append("- Low or negative profit margin.\n");
        }

        if (income.compareTo(BigDecimal.ZERO) > 0
                && expenses.compareTo(income) < 0) {

            score += 20;
            evaluation.append("- Revenue exceeds expenses.\n");

        } else {

            evaluation.append("- Expenses are equal to or higher than revenue.\n");
        }

        if (incomeCategories.size() >= 3) {

            score += 15;
            evaluation.append("- Multiple revenue categories are present.\n");

        } else if (incomeCategories.size() == 2) {

            score += 10;
            evaluation.append("- Two revenue categories are present.\n");

        } else {

            evaluation.append("- Revenue diversification is limited.\n");
        }

        if (income.compareTo(BigDecimal.ZERO) > 0
                && !incomeCategories.isEmpty()) {

            BigDecimal largestSource = incomeCategories.values()
                    .stream()
                    .max(BigDecimal::compareTo)
                    .orElse(BigDecimal.ZERO);

            BigDecimal concentration = largestSource
                    .multiply(BigDecimal.valueOf(100))
                    .divide(income, 2, RoundingMode.HALF_UP);

            if (concentration.compareTo(BigDecimal.valueOf(50)) < 0) {

                score += 10;
                evaluation.append("- Revenue is relatively diversified.\n");

            } else {

                evaluation.append("- Revenue is concentrated in one source.\n");
            }
        }

        String healthStatus;

        if (score >= 80) {

            healthStatus = "GOOD FINANCIAL CONDITION";

        } else if (score >= 60) {

            healthStatus = "MODERATE FINANCIAL CONDITION";

        } else if (score >= 40) {

            healthStatus = "WEAK FINANCIAL CONDITION";

        } else {

            healthStatus = "CRITICAL FINANCIAL CONDITION";
        }

        return """
                FINANCIAL HEALTH EVALUATION

                Revenue: %s
                Expenses: %s
                Net profit: %s
                Profit margin: %s

                Financial health score: %d / 100

                Overall assessment:
                %s

                EVALUATION DETAILS:

                %s

                Note:
                This is an indicative scoring model, not an audited financial rating.
                It does not account for debt, cash reserves, assets or liabilities.
                """.formatted(
                formatMoney(income),
                formatMoney(expenses),
                formatMoney(profit),
                formatPercentage(margin),
                score,
                healthStatus,
                evaluation
        );
    }

    // ==================================================
    // 10. GENERATE FINANCIAL RECOMMENDATIONS
    // ==================================================

    @Tool(
            name = "generateRecommendations",
            description = """
                    Generates financial recommendations based on the company's
                    recorded revenue, expenses, profit, expense categories
                    and revenue sources.
                    Identifies opportunities to reduce expenses,
                    improve profitability and reduce financial risks.
                    Use when the user asks how to improve company finances.
                    """
    )
    public String generateRecommendations(
            @ToolParam(description = "Reporting period")
            String period,
            ToolContext context
    ) {

        Long companyId = getCompanyId(context);

        LocalDateTime[] dates = resolvePeriod(period);

        List<Transaction> transactions = getTransactions(companyId, dates);

        BigDecimal income = calculateIncome(transactions);
        BigDecimal expenses = calculateExpenses(transactions);

        BigDecimal profit = calculateProfit(income, expenses);
        BigDecimal margin = calculateMargin(profit, income);

        Map<Category, BigDecimal> expenseCategories =
                getExpenseCategories(transactions);

        Map<Category, BigDecimal> incomeCategories =
                getIncomeCategories(transactions);

        StringBuilder recommendations = new StringBuilder();

        int recommendationCount = 0;

        if (transactions.isEmpty()) {

            return "FINANCIAL RECOMMENDATIONS\n\nInsufficient transaction data to generate reliable recommendations.";
        }

        // Profitability

        if (profit.compareTo(BigDecimal.ZERO) < 0) {

            recommendations.append(
                    "1. PRIORITIZE PROFITABILITY: Expenses exceed revenue. " +
                            "Review operating costs and investigate ways to increase revenue.\n\n"
            );

            recommendationCount++;

        } else if (profit.compareTo(BigDecimal.ZERO) > 0
                && margin.compareTo(BigDecimal.valueOf(5)) < 0) {

            recommendations.append(
                    "Improve profit margin: Revenue generates a relatively small amount of net profit. " +
                            "Review pricing and operating costs.\n\n"
            );

            recommendationCount++;
        }

        // Expense recommendations

        if (!expenseCategories.isEmpty()) {

            Map.Entry<Category, BigDecimal> largestExpense =
                    expenseCategories.entrySet()
                            .stream()
                            .max(Map.Entry.comparingByValue())
                            .orElse(null);

            if (largestExpense != null
                    && expenses.compareTo(BigDecimal.ZERO) > 0) {

                BigDecimal percentage = largestExpense.getValue()
                        .multiply(BigDecimal.valueOf(100))
                        .divide(expenses, 2, RoundingMode.HALF_UP);

                recommendations.append(
                        "Review the largest expense category: "
                );

                recommendations.append(getCategoryName(largestExpense.getKey()))
                        .append(" accounts for ")
                        .append(formatPercentage(percentage))
                        .append(" of total expenses. Investigate possible cost optimization.\n\n");

                recommendationCount++;
            }
        }

        // Revenue diversification

        if (income.compareTo(BigDecimal.ZERO) > 0
                && !incomeCategories.isEmpty()) {

            BigDecimal largestSource = incomeCategories.values()
                    .stream()
                    .max(BigDecimal::compareTo)
                    .orElse(BigDecimal.ZERO);

            BigDecimal concentration = largestSource
                    .multiply(BigDecimal.valueOf(100))
                    .divide(income, 2, RoundingMode.HALF_UP);

            if (concentration.compareTo(BigDecimal.valueOf(70)) >= 0) {

                recommendations.append(
                        "Diversify revenue sources: More than 70% of revenue " +
                                "comes from one category. Consider developing additional income sources.\n\n"
                );

                recommendationCount++;
            }
        }

        // Expense and revenue balance

        if (expenses.compareTo(income) > 0) {

            recommendations.append(
                    "Control operating expenses: Current expenses exceed revenue. " +
                            "Review recurring costs and prioritize essential spending.\n\n"
            );

            recommendationCount++;
        }

        // Missing revenue

        if (income.compareTo(BigDecimal.ZERO) == 0) {

            recommendations.append(
                    "Review revenue generation: No revenue was recorded during this period. " +
                            "Verify the financial records and investigate income generation opportunities.\n\n"
            );

            recommendationCount++;
        }

        // Missing expenses

        if (expenses.compareTo(BigDecimal.ZERO) == 0) {

            recommendations.append(
                    "Verify expense records: No expenses were recorded. " +
                            "Ensure that all company expenses have been entered correctly.\n\n"
            );

            recommendationCount++;
        }

        if (recommendationCount == 0) {

            recommendations.append(
                    "The available financial indicators do not reveal obvious problems. " +
                            "Continue monitoring profitability, revenue dynamics and expense structure."
            );
        }

        return """
                FINANCIAL RECOMMENDATIONS

                Reporting period: %s to %s

                Revenue: %s
                Expenses: %s
                Net profit: %s
                Profit margin: %s

                Recommendations generated: %d

                ACTION PLAN:

                %s

                Important:
                Recommendations are based on recorded transactions.
                Actual budgets, business objectives and market conditions
                should also be considered before making financial decisions.
                """.formatted(
                dates[0].toLocalDate(),
                dates[1].toLocalDate(),
                formatMoney(income),
                formatMoney(expenses),
                formatMoney(profit),
                formatPercentage(margin),
                recommendationCount,
                recommendations
        );
    }
}
