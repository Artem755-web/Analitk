package com.example.Analitik.repository;

import com.example.Analitik.entity.UserCompanies;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserCompaniesRepository
        extends JpaRepository<UserCompanies, Long> {

    boolean existsByUserIdAndCompanyId(
            Long userId,
            Long companyId
    );

    Optional<UserCompanies> findByUserIdAndCompanyId(
            Long userId,
            Long companyId
    );

    void deleteAllByCompany_Id(Long companyId);
}