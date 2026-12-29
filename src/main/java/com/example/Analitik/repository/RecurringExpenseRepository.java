
package com.example.Analitik.repository;

import com.example.Analitik.entity.RecurringExpense;
import com.example.Analitik.entity.Type.RecurringFrequency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecurringExpenseRepository
        extends JpaRepository<RecurringExpense, Long> {

    // Пошук за основними полями
    Optional<RecurringExpense> findByTitle(String title);

    Optional<RecurringExpense> findByDescription(String description);

    Optional<RecurringExpense> findByCurrency(String currency);

    Optional<RecurringExpense> findByAmount(BigDecimal amount);

    // Пошук за датами
    List<RecurringExpense> findByStartDate(LocalDate startDate);

    List<RecurringExpense> findByEndDate(LocalDate endDate);

    List<RecurringExpense> findByNextPaymentDate(LocalDate nextPaymentDate);

    // Пошук за частотою повторення
    List<RecurringExpense> findByFrequency(RecurringFrequency frequency);

    // Пошук за статусом
    List<RecurringExpense> findByActive(Boolean active);

    // Пошук за компанією
    List<RecurringExpense> findByCompanyId(Long companyId);

    // Пошук за датою створення та оновлення
    List<RecurringExpense> findByCreatedAt(LocalDate createdAt);

    List<RecurringExpense> findByUpdatedAt(LocalDate updatedAt);

    // Пошук за назвою без урахування регістру
    List<RecurringExpense> findByTitleContainingIgnoreCase(String title);

    // Пошук усіх витрат конкретної компанії
    List<RecurringExpense> findAllByCompanyId(Long companyId);

    // Пошук активних витрат конкретної компанії
    List<RecurringExpense> findAllByCompanyIdAndActiveTrue(Long companyId);
}
