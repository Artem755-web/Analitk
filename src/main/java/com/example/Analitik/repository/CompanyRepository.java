
package com.example.Analitik.repository;

import com.example.Analitik.entity.Company;
import com.example.Analitik.entity.Type.CurrencyType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyRepository extends JpaRepository<Company, Long> {

    boolean existsByName(String name);

    boolean existsByTaxNumber(String taxNumber);

    Optional<Company> findByName(String name);

    Optional<Company> findByDescription(String description);

    Optional<Company> findByIndustry(String industry);

    Optional<Company> findByTaxNumber(String taxNumber);

    Optional<Company> findByCountry(String country);

    Optional<Company> findByCurrency(CurrencyType currency);

    List<Company> findAllByDescriptionContaining(String description);

    List<Company> findAllByIndustry(String industry);

    List<Company> findAllByCountry(String country);

    List<Company> findAllByCurrency(CurrencyType currency);

    List<Company> findAllByCreatedAt(LocalDateTime createdAt);

    List<Company> findAllByUpdatedAt(LocalDateTime updatedAt);

    List<Company> findByTransactions_Id(Long transactionId);

    List<Company> findBySubscriptions_Id(Long subscriptionId);
}
