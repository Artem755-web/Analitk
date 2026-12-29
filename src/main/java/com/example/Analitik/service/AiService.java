
package com.example.Analitik.service;

import com.example.Analitik.exception.ai.AiProviderException;

import com.example.Analitik.dto.*;
import com.example.Analitik.entity.*;
import com.example.Analitik.entity.Type.Acceptable;
import com.example.Analitik.entity.Type.AiModel;
import com.example.Analitik.entity.Type.AnalysisType;
import com.example.Analitik.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
public class AiService {

    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final ChatClient gemini;
    private final TransactionService transactionService;
    private final SubscriptionRepository subscriptionRepository;
    private final FinancialReportService financialReportService;
    private final TransactionRepository transactionRepository;
    private final AiAnalysisRepository aiAnalysisRepository;

    public AiService(
            @Qualifier("GeminiAI") ChatClient gemini,
            CompanyRepository companyRepository,
            UserRepository userRepository,
            TransactionService transactionService,
            TransactionRepository transactionRepository,
            SubscriptionRepository subscriptionRepository,
            FinancialReportService financialReportService,
            AiAnalysisRepository aiAnalysisRepository
    ) {
        this.gemini = gemini;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.transactionService = transactionService;
        this.transactionRepository = transactionRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.financialReportService = financialReportService;
        this.aiAnalysisRepository = aiAnalysisRepository;
    }

    // ---------------------------------------------------------
    // 1. Загальний фінансовий аналіз
    // ---------------------------------------------------------

    public AiAnalysisResponse analyzeFinancialData(
            Long companyId,
            FinancialReportRequest request,
            FinancialReportService financialReportService
    ) {

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Company not found"));

        FinancialReportResponse report =
                financialReportService.generateReport(companyId, request);

        String prompt = """
                Ти — професійний фінансовий аналітик.

                Проаналізуй фінансові показники компанії.

                Компанія: %s

                Дохід: %s
                Витрати: %s
                Чистий прибуток: %s
                Рентабельність: %s

                Статистика витрат за категоріями:
                %s

                На основі цих даних:

                1. Проаналізуй фінансовий стан компанії.
                2. Визнач проблемні місця.
                3. Знайди потенційні фінансові ризики.
                4. Запропонуй рекомендації для бізнесу.

                Вимоги:
                - Не вигадуй фінансових показників.
                - Використовуй тільки надані дані.
                - Якщо інформації недостатньо, повідом про це.
                - Розділяй підтверджені факти та припущення.
                - Пояснюй причини своїх висновків.

                Поверни структурований фінансовий аналіз.
                """.formatted(
                company.getName(),
                report.getTotalIncome(),
                report.getTotalExpenses(),
                report.getNetProfit(),
                report.getProfitMargin(),
                report.getCategoryStatistics()
        );

        String aiResponse = generateAiResponse(prompt);

        AiAnalysisResponse response = new AiAnalysisResponse();
        response.setAnalysis(Collections.singletonList(aiResponse));

        return response;
    }

    // ---------------------------------------------------------
    // 2. Генерація рекомендацій
    // ---------------------------------------------------------

    public AiAnalysisResponse generateRecommendations(
            Long userId,
            Long companyId,
            FinancialReportRequest request,
            FinancialReportService reportService
    ) {

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Company not found"));

        checkCompanyAccess(userId, companyId);

        FinancialReportResponse report =
                reportService.generateReport(companyId, request);

        String prompt = """
                You are an experienced financial analyst specializing in
                business financial optimization.

                Analyze the following financial data:

                Company: %s
                Total income: %s
                Total expenses: %s
                Net profit: %s
                Profit margin: %s
                Reporting period: %s - %s

                Your responsibilities:

                1. Identify the company's financial strengths.
                2. Detect inefficient financial processes.
                3. Identify opportunities to increase revenue.
                4. Find opportunities to reduce unnecessary expenses.
                5. Suggest ways to improve profit margins.
                6. Identify potential financial risks.
                7. Provide practical recommendations.

                Requirements:

                - Use only the provided financial data.
                - Do not invent financial figures.
                - Explain why each recommendation could improve performance.
                - Prioritize recommendations by potential business impact.
                - If there is insufficient data, explicitly mention it.

                Return a structured financial analysis.
                """.formatted(
                company.getName(),
                report.getTotalIncome(),
                report.getTotalExpenses(),
                report.getNetProfit(),
                report.getProfitMargin(),
                report.getStartDate(),
                report.getEndDate()
        );

        String recommendation = generateAiResponse(prompt);

        AiAnalysisResponse response = new AiAnalysisResponse();
        response.setAnalysis(Collections.singletonList(recommendation));

        return response;
    }

    // ---------------------------------------------------------
    // 3. Аналіз витрат
    // ---------------------------------------------------------

    public AiAnalysisResponse analyzeExpenses(
            Long userId,
            Long companyId,
            List<Transaction> transactions,
            FinancialReportService financialReportService
    ) {

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Company not found"));

        checkCompanyAccess(userId, companyId);

        if (transactions == null || transactions.isEmpty()) {
            throw new ResourceNotFoundException(
                    "No transactions found for analysis"
            );
        }

        BigDecimal totalExpenses =
                financialReportService.calculateTotalExpenses(transactions);

        Map<Category, BigDecimal> expensesByCategory =
                financialReportService.groupExpensesByCategory(transactions);

        String categories = formatCategoryStatistics(expensesByCategory);

        String prompt = """
                You are an experienced financial analyst.

                Analyze the company's expenses.

                Company: %s
                Total expenses: %s

                Expenses by category:
                %s

                Your responsibilities:

                1. Identify the largest expense categories.
                2. Analyze the distribution of expenses.
                3. Detect potentially inefficient expenses.
                4. Identify opportunities to optimize expenses.
                5. Suggest practical cost reduction strategies.

                Requirements:

                - Use only the provided financial data.
                - Do not invent financial figures.
                - Historical data is not provided, so do not claim
                  that expenses increased or decreased over time.
                - Do not classify expenses as unnecessary without evidence.
                - Explain your recommendations.
                - Mention when additional data is needed.

                Return a structured financial analysis.
                """.formatted(
                company.getName(),
                totalExpenses,
                categories
        );

        String aiResponse = generateAiResponse(prompt);

        AiAnalysisResponse response = new AiAnalysisResponse();
        response.setAnalysis(Collections.singletonList(aiResponse));

        return response;
    }

    // ---------------------------------------------------------
    // 4. Аналіз доходів
    // ---------------------------------------------------------

    public AiAnalysisResponse analyzeRevenue(
            Long companyId,
            Long userId,
            List<Transaction> transactions,
            FinancialReportRequest request,
            FinancialReportService reportService
    ) {

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Company not found"));

        checkCompanyAccess(userId, companyId);

        if (transactions == null || transactions.isEmpty()) {
            throw new ResourceNotFoundException(
                    "No transactions found for revenue analysis"
            );
        }

        BigDecimal income =
                reportService.calculateTotalIncome(transactions);

        if (income == null) {
            throw new IllegalStateException(
                    "Unable to calculate total income"
            );
        }

        Map<Category, BigDecimal> incomeByCategory =
                reportService.groupIncomeByCategory(transactions);

        String categories = formatCategoryStatistics(incomeByCategory);

        String prompt = """
                You are an experienced financial analyst specializing
                in business revenue analysis and growth optimization.

                Analyze the following financial data:

                Company: %s
                Total revenue: %s

                Revenue by category:
                %s

                Your responsibilities:

                1. Identify the largest revenue categories.
                2. Analyze the distribution of revenue.
                3. Evaluate the available revenue sources.
                4. Identify potential risks related to revenue concentration.
                5. Suggest practical opportunities to increase revenue.
                6. Identify revenue categories with potential for growth.

                Requirements:

                - Base your analysis only on the provided financial data.
                - Do not invent financial figures or business activities.
                - Historical data is not provided unless explicitly included.
                - Do not assume that the largest revenue category is the
                  most profitable without expense data.
                - Distinguish between revenue and profit.
                - Explain the reasoning behind each conclusion.
                - Explicitly mention insufficient or missing data.

                Return a structured revenue analysis.
                """.formatted(
                company.getName(),
                income,
                categories
        );

        String aiResponse = generateAiResponse(prompt);

        AiAnalysisResponse response = new AiAnalysisResponse();
        response.setAnalysis(Collections.singletonList(aiResponse));

        return response;
    }

    // ---------------------------------------------------------
    // 5. Виявлення фінансових ризиків
    // ---------------------------------------------------------

    public AiAnalysisResponse detectFinancialRisks(
            Long companyId,
            Long userId,
            List<Transaction> transactions,
            FinancialReportRequest request,
            TransactionService transactionService,
            FinancialReportService reportService,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Acceptable acceptable,
            Company company,
            List<TransactionResponse> responses
    ) {

        Company foundCompany = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Company not found"));

        checkCompanyAccess(userId, companyId);

        if (transactions == null || transactions.isEmpty()) {
            throw new ResourceNotFoundException(
                    "No transactions found for risk analysis"
            );
        }

        FinancialReportResponse report =
                reportService.generateReport(companyId, request);

        String prompt = """
                You are an experienced financial risk analyst.

                Your task is to identify potential financial risks
                and evaluate the company's financial stability.

                Company: %s

                Reporting period: %s - %s

                Financial report:
                %s

                Transactions:
                %s

                Your responsibilities:

                1. Identify situations where expenses may be excessive.
                2. Identify possible profitability problems.
                3. Detect excessive dependence on a single revenue category.
                4. Identify concentration of expenses in one category.
                5. Identify potential threats to financial stability.
                6. Evaluate the severity of each identified risk.
                7. Provide recommendations to reduce financial risks.

                Requirements:

                - Use only the provided financial data.
                - Never invent financial figures or historical trends.
                - Do not claim that indicators are declining without
                  historical data.
                - Explain the evidence supporting each risk.
                - Distinguish confirmed problems from potential risks.
                - Prioritize risks by severity: HIGH, MEDIUM, LOW.
                - Mention missing or insufficient data.

                Return a structured financial risk assessment containing:
                1. Identified risks.
                2. Evidence supporting each risk.
                3. Risk severity.
                4. Potential financial impact.
                5. Recommended mitigation actions.
                6. Overall financial risk assessment.
                """.formatted(
                foundCompany.getName(),
                startDate,
                endDate,
                report,
                transactions
        );

        AiAnalysisResponse response = gemini.prompt()
                .user(prompt)
                .call()
                .entity(AiAnalysisResponse.class);

        if (response == null) {
            throw new IllegalStateException(
                    "AI failed to generate financial risk analysis"
            );
        }

        return response;
    }

    // ---------------------------------------------------------
    // 6. Порівняння фінансових періодів
    // ---------------------------------------------------------

    public AiAnalysisResponse compareFinancialPeriods(
            Long userId,
            Long companyId,
            FinancialReportRequest request2,
            SubscriptionRequest request,
            FinancialReportService reportService,
            BigDecimal previous,
            BigDecimal current
    ) {

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Company not found"));

        checkCompanyAccess(userId, companyId);

        List<FinancialReportResponse> financialReportResponses =
                reportService.generateComparisonReport(companyId, request2);

        if (financialReportResponses == null
                || financialReportResponses.isEmpty()) {
            throw new ResourceNotFoundException(
                    "Financial reports for comparison were not found"
            );
        }

        if (previous == null || current == null) {
            throw new IllegalArgumentException(
                    "Previous and current values cannot be null"
            );
        }

        BigDecimal difference =
                reportService.calculateDifference(current, previous);

        BigDecimal percentageChange =
                reportService.calculatePercentageChange(current, previous);

        String prompt = """
                You are an experienced financial analyst specializing
                in business performance analysis.

                Company: %s

                Financial reports:
                %s

                Previous period value: %s
                Current period value: %s

                Calculated difference: %s
                Percentage change: %s

                Your responsibilities:

                1. Analyze the changes between the reporting periods.
                2. Explain positive financial trends.
                3. Identify negative financial trends.
                4. Evaluate the changes in financial performance.
                5. Explain possible financial problems.
                6. Provide recommendations for improvement.

                Requirements:

                - Use only the provided financial data.
                - Never invent financial figures.
                - Distinguish correlation from confirmed causation.
                - Do not automatically classify increasing expenses
                  as negative if income and profit are also growing.
                - If previous values are zero, mention that percentage
                  change may not be meaningful.
                - Clearly distinguish positive, negative and neutral trends.

                Return a structured financial comparison.
                """.formatted(
                company.getName(),
                financialReportResponses,
                previous,
                current,
                difference,
                percentageChange
        );

        String aiResponse = generateAiResponse(prompt);

        AiAnalysisResponse response = new AiAnalysisResponse();
        response.setAnalysis(Collections.singletonList(aiResponse));

        return response;
    }

    // ---------------------------------------------------------
    // 7. Відповіді на фінансові запитання користувача
    // ---------------------------------------------------------

    public String askFinancialQuestion(
            Long companyId,
            Long userId,
            FinancialReportRequest request,
            String question
    ) {

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Company not found"));

        checkCompanyAccess(userId, companyId);

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException(
                    "Question cannot be empty"
            );
        }

        String normalizedQuestion = question.toLowerCase(Locale.ROOT);

        // Conceptual questions should not trigger database report generation.
        // This keeps simple explanations independent from the company's ledger.
        boolean conceptualQuestion = normalizedQuestion.contains("поясни")
                || normalizedQuestion.contains("різниц")
                || normalizedQuestion.contains("що таке")
                || normalizedQuestion.contains("визначення")
                || normalizedQuestion.contains("формул");

        boolean needsReport = !conceptualQuestion && (
                normalizedQuestion.contains("прибут")
                        || normalizedQuestion.contains("дохід")
                        || normalizedQuestion.contains("витрат")
                        || normalizedQuestion.contains("рентабель")
                        || normalizedQuestion.contains("фінанс"));

        boolean needsTransactions = !conceptualQuestion && (
                normalizedQuestion.contains("транзакц")
                        || normalizedQuestion.contains("операц")
                        || normalizedQuestion.contains("платіж")
                        || normalizedQuestion.contains("категор"));

        if (!conceptualQuestion && !needsReport && !needsTransactions) {
            needsReport = true;
        }

        FinancialReportResponse report = null;

        if (needsReport) {
            report = financialReportService.generateReport(
                    companyId,
                    request
            );
        }

        List<Transaction> transactions = Collections.emptyList();

        if (needsTransactions) {

            transactions = transactionRepository
                    .findByCompany_IdAndTransactionDateBetween(
                            companyId,
                            request.getCreatedAt().toLocalDate(),
                            request.getEndDate().toLocalDate()
                    );
        }

        String financialContext = """
                Company: %s

                Financial report:
                %s

                Transactions:
                %s
                """.formatted(
                company.getName(),
                report != null ? report : "Not requested",
                transactions
        );

        String questionForAi = conceptualQuestion
                ? "Це загальне поняттєве питання з фінансів. Дай відповідь на основі стандартних бухгалтерських визначень; дані компанії для відповіді не потрібні.\n\n" + question
                : question;

        String taskMode = conceptualQuestion
                ? "Це загальне навчальне питання. Використовуй стандартні фінансові та бухгалтерські визначення; не вимагай даних компанії."
                : "Це питання про фінанси компанії. Використовуй лише наведений контекст та не вигадуй чисел.";

        String prompt = """
                You are an experienced financial AI assistant. Answer in Ukrainian
                when the user writes in Ukrainian.

                Task mode:
                %s

                Financial context:
                %s

                User question:
                %s

                Requirements:
                - Never invent company-specific financial figures.
                - If company data is needed but missing, say so clearly.
                - Explain financial indicators in plain language.
                - Distinguish confirmed facts from assumptions.
                - Never expose information from other companies.
                - Provide practical recommendations when appropriate.

                Return a clear and structured answer.
                """.formatted(
                taskMode,
                financialContext,
                questionForAi
        );

        return generateAiResponse(prompt);
    }

    // ---------------------------------------------------------
    // 8. Збереження AI-аналізу в базу даних
    // ---------------------------------------------------------

    public AiAnalysis saveAnalysis(
            Long companyId,
            Long userId,
            AnalysisType analysisType,
            String aiResult,
            AiModel aiModel,
            Integer tokenCount
    ) {

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Company not found with ID: " + companyId
                        ));

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found with ID: " + userId
                        ));

        checkCompanyAccess(userId, companyId);

        if (aiResult == null || aiResult.isBlank()) {
            throw new IllegalArgumentException(
                    "AI result cannot be empty"
            );
        }

        AiAnalysis analysis = AiAnalysis.builder()
                .company(company)
                .user(user)
                .analysisType(analysisType)
                .aiResult(aiResult)
                .aiModel(aiModel)
                .tokenCount(tokenCount)
                .build();

        return aiAnalysisRepository.save(analysis);
    }

    // ---------------------------------------------------------
    // 9. Допоміжний метод: перевірка доступу до компанії
    // ---------------------------------------------------------

    private void checkCompanyAccess(Long userId, Long companyId) {

        if (!userRepository.existsByIdAndCompany_Id(userId, companyId)) {
            throw new AccessDeniedException(
                    "You don't have access to this company"
            );
        }
    }

    // ---------------------------------------------------------
    // 10. Допоміжний метод: форматування категорій
    // ---------------------------------------------------------

    private String formatCategoryStatistics(
            Map<Category, BigDecimal> statistics
    ) {

        if (statistics == null || statistics.isEmpty()) {
            return "No category statistics available";
        }

        return statistics.entrySet()
                .stream()
                .map(entry -> {
                    String categoryName = entry.getKey() != null
                            ? entry.getKey().getName()
                            : "Unknown category";

                    return categoryName + ": " + entry.getValue();
                })
                .collect(Collectors.joining("\n"));
    }

    // ---------------------------------------------------------
    // 11. Допоміжний метод: виклик Gemini
    // ---------------------------------------------------------

    private String generateAiResponse(String prompt) {
        try {
            String response = gemini.prompt()
                    .user(prompt)
                    .call()
                    .content();

            if (response == null || response.isBlank()) {
                throw new IllegalStateException("AI returned an empty response");
            }
            return response;
        } catch (Exception exception) {
            log.error("AI Assistant provider call failed", exception);
            throw new AiProviderException(
                    "AI-помічник зараз не може отримати відповідь від AI-провайдера. " +
                    "Перевір модель і API-ключ у конфігурації та журнал сервера.",
                    exception
            );
        }
    }
}
