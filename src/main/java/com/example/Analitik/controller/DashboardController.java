package com.example.Analitik.controller;

import com.example.Analitik.entity.Company;
import com.example.Analitik.entity.Transaction;
import com.example.Analitik.entity.User;
import com.example.Analitik.entity.Type.TransactionType;
import com.example.Analitik.entity.UserCompanies;
import com.example.Analitik.repository.TransactionRepository;
import com.example.Analitik.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<DashboardResponse> getDashboard(
            @RequestParam(required = false) Long companyId,
            Authentication authentication
    ) {
        // Anonymous visitors receive an empty demo dashboard. Personal company
        // and transaction data is only returned to an authenticated user.
        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return ResponseEntity.ok(
                    DashboardResponse.empty("Demo", List.of())
            );
        }

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        List<CompanyOption> companies = user.getUserCompanies().stream()
                .map(uc -> new CompanyOption(
                        uc.getCompany().getId(),
                        uc.getCompany().getName(),
                        uc.getCompany().getCurrency() == null
                                ? ""
                                : uc.getCompany().getCurrency().name()
                ))
                .toList();
        if (companies.isEmpty()) {
            return ResponseEntity.ok(
                    DashboardResponse.empty(user.getFirstName(), companies)
            );
        }

        Long selectedId = companyId == null
                ? companies.get(0).id()
                : companyId;

        Company company = user.getUserCompanies().stream()
                .map(UserCompanies::getCompany)
                .filter(c -> c.getId().equals(selectedId))
                .findFirst()
                .orElseThrow(() -> new AccessDeniedException(
                        "You do not have access to this company"
                ));

        List<Transaction> all =
                transactionRepository.findByCompany_Id(selectedId);

        LocalDate today = LocalDate.now();
        YearMonth thisMonth = YearMonth.from(today);
        YearMonth previousMonth = thisMonth.minusMonths(1);

        List<Transaction> current = all.stream()
                .filter(t -> t.getTransactionDate() != null
                        && YearMonth.from(t.getTransactionDate())
                        .equals(thisMonth))
                .toList();

        List<Transaction> previous = all.stream()
                .filter(t -> t.getTransactionDate() != null
                        && YearMonth.from(t.getTransactionDate())
                        .equals(previousMonth))
                .toList();

        BigDecimal revenue = total(current, TransactionType.INCOME);
        BigDecimal expenses = total(current, TransactionType.EXPENSE);
        BigDecimal profit = revenue.subtract(expenses);

        BigDecimal margin = revenue.signum() == 0
                ? BigDecimal.ZERO
                : profit.multiply(BigDecimal.valueOf(100))
                .divide(revenue, 2, RoundingMode.HALF_UP);

        BigDecimal previousRevenue =
                total(previous, TransactionType.INCOME);

        BigDecimal previousExpenses =
                total(previous, TransactionType.EXPENSE);

        BigDecimal previousProfit =
                previousRevenue.subtract(previousExpenses);

        // Monthly cash flow for the last 12 months
        List<MonthlyCashFlow> monthly = new ArrayList<>();

        for (int i = 11; i >= 0; i--) {

            YearMonth month = thisMonth.minusMonths(i);

            List<Transaction> monthTransactions = all.stream()
                    .filter(t -> t.getTransactionDate() != null
                            && YearMonth.from(t.getTransactionDate())
                            .equals(month))
                    .toList();

            monthly.add(new MonthlyCashFlow(
                    month.format(DateTimeFormatter.ofPattern("MMM")),
                    total(monthTransactions, TransactionType.INCOME),
                    total(monthTransactions, TransactionType.EXPENSE)
            ));
        }

        // Recent transactions
        List<RecentTransaction> recent = all.stream()
                .sorted(Comparator.comparing(
                        Transaction::getTransactionDate,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .limit(6)
                .map(t -> new RecentTransaction(
                        t.getId(),
                        t.getDescription(),
                        t.getCategory() == null
                                ? "Uncategorized"
                                : t.getCategory().getName(),
                        t.getTransactionDate(),
                        t.getAmount(),
                        t.getType().name(),
                        t.getCurrency() == null
                                ? ""
                                : t.getCurrency().name()
                ))
                .toList();

        // Expense breakdown by category
        Map<String, BigDecimal> byCategory = current.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .filter(t -> t.getAmount() != null)
                .collect(Collectors.groupingBy(
                        t -> t.getCategory() == null
                                ? "Uncategorized"
                                : t.getCategory().getName(),
                        LinkedHashMap::new,
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                Transaction::getAmount,
                                BigDecimal::add
                        )
                ));

        List<ExpenseCategory> breakdown = byCategory.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>
                        comparingByValue().reversed())
                .map(e -> new ExpenseCategory(
                        e.getKey(),
                        e.getValue(),
                        expenses.signum() == 0
                                ? BigDecimal.ZERO
                                : e.getValue()
                                .multiply(BigDecimal.valueOf(100))
                                .divide(
                                        expenses,
                                        1,
                                        RoundingMode.HALF_UP
                                )
                ))
                .toList();

        DashboardResponse response = new DashboardResponse(
                user.getFirstName(),
                company.getId(),
                company.getName(),
                company.getCurrency() == null
                        ? ""
                        : company.getCurrency().name(),
                revenue,
                expenses,
                profit,
                margin,
                percentChange(revenue, previousRevenue),
                percentChange(expenses, previousExpenses),
                percentChange(profit, previousProfit),
                monthly,
                recent,
                breakdown,
                companies
        );

        return ResponseEntity.ok(response);
    }

    private BigDecimal total(
            List<Transaction> transactions,
            TransactionType type
    ) {
        return transactions.stream()
                .filter(t -> t.getType() == type && t.getAmount() != null)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal percentChange(
            BigDecimal current,
            BigDecimal previous
    ) {
        if (previous == null || previous.signum() == 0) {
            return BigDecimal.ZERO;
        }

        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous.abs(), 1, RoundingMode.HALF_UP);
    }

    // DTO records

    public record CompanyOption(
            Long id,
            String name,
            String currency
    ) {}

    public record MonthlyCashFlow(
            String month,
            BigDecimal revenue,
            BigDecimal expenses
    ) {}

    public record RecentTransaction(
            Long id,
            String description,
            String category,
            LocalDate date,
            BigDecimal amount,
            String type,
            String currency
    ) {}

    public record ExpenseCategory(
            String category,
            BigDecimal amount,
            BigDecimal percent
    ) {}

    public record DashboardResponse(
            String firstName,
            Long companyId,
            String companyName,
            String currency,
            BigDecimal totalRevenue,
            BigDecimal totalExpenses,
            BigDecimal netProfit,
            BigDecimal profitMargin,
            BigDecimal revenueChangePercent,
            BigDecimal expensesChangePercent,
            BigDecimal profitChangePercent,
            List<MonthlyCashFlow> monthlyCashFlow,
            List<RecentTransaction> recentTransactions,
            List<ExpenseCategory> expenseBreakdown,
            List<CompanyOption> companies
    ) {

        static DashboardResponse empty(
                String firstName,
                List<CompanyOption> companies
        ) {
            return new DashboardResponse(
                    firstName,
                    null,
                    null,
                    "",
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    List.of(),
                    List.of(),
                    List.of(),
                    companies
            );
        }
    }
}

