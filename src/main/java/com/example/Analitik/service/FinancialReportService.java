package com.example.Analitik.service;

import com.example.Analitik.dto.FinancialReportRequest;
import com.example.Analitik.dto.FinancialReportResponse;
import com.example.Analitik.entity.Category;
import com.example.Analitik.entity.Company;
import com.example.Analitik.entity.Transaction;
import com.example.Analitik.entity.Type.TransactionType;
import com.example.Analitik.entity.Type.categoryType;
import com.example.Analitik.repository.CompanyRepository;
import com.example.Analitik.repository.RecurringExpenseRepository;
import com.example.Analitik.repository.TransactionRepository;
import com.example.Analitik.repository.UserRepository;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.stereotype.Service;
import org.springframework.cache.annotation.Cacheable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Getter
@Service
@AllArgsConstructor
public class FinancialReportService {

    private final CompanyRepository companyRepository;
    private final RecurringExpenseRepository recurringExpenseRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;



    @Cacheable(cacheNames = "financialReports", key = "#id + ':' + #request.createdAt + ':' + #request.endDate")
    public FinancialReportResponse generateReport(Long id, FinancialReportRequest request ) {

        Company company1 = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        List<Transaction> transactions =
                transactionRepository.findByCompany_IdAndTransactionDateBetween(
                        id,
                        request.getCreatedAt().toLocalDate(),
                        request.getEndDate().toLocalDate()
                );

        BigDecimal totalIncome = calculateTotalIncome(transactions);
        BigDecimal totalExpenses = calculateTotalExpenses(transactions);
        BigDecimal netProfit = calculateNetProfit(totalIncome, totalExpenses);
        Map<categoryType, BigDecimal> categoryStatistics =
                getCategoryStatistics(transactions);

        BigDecimal profitMargin = calculateProfitMargin(netProfit, totalIncome);

        FinancialReportResponse reportResponse = new FinancialReportResponse();

        reportResponse.setCreatedAt(request.getCreatedAt());
        reportResponse.setEndDate(request.getEndDate());

        reportResponse.setTransactionCount((long) transactions.size());
        reportResponse.setTotalIncome(totalIncome);
        reportResponse.setTotalExpenses(totalExpenses);
        reportResponse.setNetProfit(netProfit);
        reportResponse.setProfitMargin(profitMargin);

        reportResponse.setCategoryStatistics(categoryStatistics);
        return reportResponse;
    }




    public BigDecimal calculateTotalIncome(List<Transaction> transactions){

        BigDecimal totalIncome = BigDecimal.ZERO;

        for(Transaction transaction : transactions){
            if(transaction.getType() == TransactionType.INCOME){
                totalIncome = totalIncome.add(transaction.getAmount());
            }
        }
        return totalIncome;
    }

    public BigDecimal calculateTotalExpenses(List<Transaction> transactions){
        BigDecimal totalExpenses = BigDecimal.ZERO;

        for(Transaction transaction : transactions){
            if (transaction.getType() == TransactionType.EXPENSE) {
                totalExpenses = totalExpenses.add(transaction.getAmount());
            }
        }
        return totalExpenses;
    }

    public BigDecimal calculateNetProfit(BigDecimal totalIncome, BigDecimal totalExpenses){
        return totalIncome.subtract(totalExpenses);
    }


    public Map<categoryType, BigDecimal> getCategoryStatistics(
            List<Transaction> transactions) {

        Map<categoryType, BigDecimal> categoryTotals = new HashMap<>();

        for (Transaction transaction : transactions) {

            if (transaction.getType() == TransactionType.EXPENSE) {

                categoryTotals.merge(
                        transaction.getCategory().getType(),
                        transaction.getAmount(),
                        BigDecimal::add
                );
            }
        }

        return categoryTotals;
    }

    public BigDecimal calculateProfitMargin(BigDecimal netProfit, BigDecimal revenue) {

        if (netProfit == null) {
            throw new IllegalArgumentException("Net profit cannot be null");
        }

        // A period without revenue has a zero margin for dashboard/reporting purposes.
        if (revenue == null || revenue.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        return netProfit
                .divide(revenue, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getCategoryStatistics(Transaction[] transactions, Transaction transaction) {

        Map<categoryType, BigDecimal> categoryTotals = new HashMap<>();
        for (Transaction transaction1 : transactions) {
            if (transaction.getType() == TransactionType.EXPENSE) {
                categoryTotals.merge(
                        transaction.getCategory().getType(),
                        transaction.getAmount(),
                        BigDecimal::add
                );

            }
        }
        return categoryTotals.merge(
                transaction.getCategory().getType(),
                transaction.getAmount(),
                BigDecimal::add
        );


    }


    public Map<Category, BigDecimal> groupExpensesByCategory(List<Transaction> transactions) {

        return transactions.stream()
                .filter(transaction -> transaction.getType() == TransactionType.EXPENSE)
                .collect(Collectors.groupingBy(
                        Transaction::getCategory,
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                Transaction::getAmount,
                                BigDecimal::add
                        )
                ));
    }

    public Map<Category, BigDecimal> groupIncomeByCategory(List<Transaction> transactions) {

        return transactions.stream()
                .filter(transaction -> transaction.getType() == TransactionType.INCOME)
                .collect(Collectors.groupingBy(
                        Transaction::getCategory,
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                Transaction::getAmount,
                                BigDecimal::add
                        )
                ));
    }


    @Cacheable(cacheNames = "financialReports", key = "#companyId + ':comparison:' + #request.createdAt + ':' + #request.endDate")
    public List<FinancialReportResponse> generateComparisonReport(Long companyId,
                                                                  FinancialReportRequest request){
        LocalDate start = request.getCreatedAt().toLocalDate();
        LocalDate end = request.getEndDate().toLocalDate();

        if (start.isAfter(end)){
            throw new ResourceNotFoundException("Invalid reporting period!");
        }

        long days = ChronoUnit.DAYS.between(start, end) + 1;

        LocalDate previousEnd = start.minusDays(1);
        LocalDate previousStart = previousEnd.minusDays(days - 1);

        FinancialReportRequest previousRequest = new FinancialReportRequest();

        previousRequest.setCreatedAt(previousStart.atStartOfDay());
        previousRequest.setEndDate(previousEnd.atTime(LocalTime.MAX));

        FinancialReportResponse previousReport =
                generateReport(companyId, previousRequest);

        FinancialReportResponse currentReport =
                generateReport(companyId, request);


        return List.of(previousReport, currentReport);


    }

    public BigDecimal calculateDifference(
            BigDecimal current,
            BigDecimal previous) {

        return current.subtract(previous);
    }

    public BigDecimal calculatePercentageChange(
            BigDecimal current,
            BigDecimal previous) {

        if (previous.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }

        return current.subtract(previous)
                .divide(previous, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100));
    }
}
