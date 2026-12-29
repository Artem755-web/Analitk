package com.example.Analitik.repository;

import com.example.Analitik.entity.Transaction;
import com.example.Analitik.entity.Type.CurrencyType;
import com.example.Analitik.entity.Type.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface TransactionRepository
        extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByIdAndCompany_Id(
            Long id,
            Long companyId
    );

    List<Transaction> findByCompany_Id(Long companyId);

    List<Transaction> findByCompany_IdAndType(
            Long companyId,
            TransactionType type
    );

    List<Transaction> findByCompany_IdAndTransactionDateBetween(
            Long companyId,
            LocalDate startDate,
            LocalDate endDate
    );


    boolean existsByCompany_IdAndTransactionDateAndAmountAndTypeAndCurrencyAndDescription(
            Long companyId,
            LocalDate transactionDate,
            BigDecimal amount,
            TransactionType type,
            CurrencyType currency,
            String description
    );


}