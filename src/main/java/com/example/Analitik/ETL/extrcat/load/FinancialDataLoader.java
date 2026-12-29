package com.example.Analitik.ETL.extrcat.load;


import com.example.Analitik.ETL.extrcat.Transform.TransformedRecord;
import com.example.Analitik.entity.Category;
import com.example.Analitik.entity.Company;
import com.example.Analitik.entity.Transaction;
import com.example.Analitik.entity.Type.categoryType;
import com.example.Analitik.repository.CategoryRepository;
import com.example.Analitik.repository.CompanyRepository;
import com.example.Analitik.repository.TransactionRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FinancialDataLoader
        implements DataLoader<TransformedRecord, LoadResult> {

    private final TransactionRepository transactionRepository;
    private final CompanyRepository companyRepository;
    private final CategoryRepository categoryRepository;
    @Override
    @Transactional
    public LoadResult load(
            TransformedRecord record,
            Long companyId
    ) {
        return loadAll(List.of(record), companyId);
    }

    @Override
    @Transactional
    public LoadResult loadAll(
            List<TransformedRecord> records,
            Long companyId
    ) {

        if (records == null) {
            throw new DataLoadException(
                    "Records cannot be null"
            );
        }

        if (companyId == null) {
            throw new DataLoadException(
                    "Company ID cannot be null"
            );
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new DataLoadException(
                        "Company not found: " + companyId
                ));

        List<Transaction> transactionsToSave =
                new ArrayList<>();

        List<LoadError> errors = new ArrayList<>();

        int skipped = 0;

        for (TransformedRecord record : records) {

            try {

                validateRecord(record);

                // Check for duplicates.
                boolean duplicate =
                        transactionRepository
                                .existsByCompany_IdAndTransactionDateAndAmountAndTypeAndCurrencyAndDescription(
                                        companyId,
                                        record.date(),
                                        record.amount(),
                                        record.type(),
                                        record.currency(),
                                        record.description()
                                );

                if (duplicate) {
                    skipped++;
                    continue;
                }

                Transaction transaction = mapToEntity(
                        record,
                        company
                );

                transactionsToSave.add(transaction);

            } catch (Exception e) {

                errors.add(new LoadError(
                        record == null ? null : record.recordId(),
                        e.getMessage() == null
                                ? "Unknown loading error"
                                : e.getMessage()
                ));
            }
        }

        try {

            if (!transactionsToSave.isEmpty()) {
                transactionRepository.saveAll(
                        transactionsToSave
                );

                transactionRepository.flush();
            }

        } catch (Exception e) {

            throw new DataLoadException(
                    "Failed to save financial transactions",
                    e
            );
        }

        int saved = transactionsToSave.size();
        int failed = errors.size();

        return new LoadResult(
                records.size(),
                saved,
                skipped,
                failed,
                errors
        );
    }

    private void validateRecord(TransformedRecord record) {

        if (record == null) {
            throw new DataLoadException(
                    "Transformed record cannot be null"
            );
        }

        if (record.date() == null) {
            throw new DataLoadException(
                    "Transaction date cannot be null"
            );
        }

        if (record.amount() == null ||
                record.amount().signum() <= 0) {

            throw new DataLoadException(
                    "Transaction amount must be positive"
            );
        }

        if (record.type() == null) {
            throw new DataLoadException(
                    "Transaction type cannot be null"
            );
        }

        if (record.currency() == null) {
            throw new DataLoadException(
                    "Currency cannot be null"
            );
        }

        if (record.description() == null ||
                record.description().isBlank()) {

            throw new DataLoadException(
                    "Description cannot be empty"
            );
        }

        if (record.category() == null ||
                record.category().isBlank()) {

            throw new DataLoadException(
                    "Category cannot be empty"
            );
        }
    }


    private Transaction mapToEntity(
            TransformedRecord record,
            Company company
    ) {

        Transaction transaction = new Transaction();

        transaction.setCompany(company);
        transaction.setAmount(record.amount());
        transaction.setCurrency(record.currency());
        transaction.setType(record.type());
        transaction.setDescription(record.description());
        transaction.setTransactionDate(record.date());

        categoryType categoryValue;
        try {
            categoryValue = categoryType.valueOf(
                    record.category().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            categoryValue = categoryType.OTHER;
        }

        final categoryType resolvedCategory = categoryValue;
        Category category = categoryRepository
                .findByCompany_IdAndType(company.getId(), resolvedCategory)
                .orElseGet(() -> {
                    Category created = new Category();
                    created.setCompany(company);
                    created.setType(resolvedCategory);
                    created.setName(resolvedCategory == categoryType.OTHER
                            ? "Інше" : resolvedCategory.name());
                    created.setDescription("Автоматично створена категорія імпорту.");
                    created.setColor("#64748b");
                    return categoryRepository.save(created);
                });

        transaction.setCategory(category);

        return transaction;
    }

}
