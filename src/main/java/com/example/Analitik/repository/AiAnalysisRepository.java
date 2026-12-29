package com.example.Analitik.repository;



import com.example.Analitik.entity.AiAnalysis;
import com.example.Analitik.entity.User;
import com.example.Analitik.entity.Company;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.example.Analitik.entity.Type.AnalysisType;

import java.util.List;

@Repository
public interface AiAnalysisRepository extends JpaRepository<AiAnalysis, Long> {

    // Отримати всі аналізи конкретної компанії
    List<AiAnalysis> findByCompany_Id(Long companyId);

    // Отримати всі аналізи конкретного користувача
    List<AiAnalysis> findByUser_Id(Long userId);

    // Знайти аналізи компанії за типом аналізу
    List<AiAnalysis> findByCompany_IdAndAnalysisType(
            Long companyId,
            com.example.Analitik.entity.Type.AnalysisType analysisType
    );

    // Отримати всі аналізи компанії за датою створення
    List<AiAnalysis> findByCompany_IdOrderByCreatedAtDesc(Long companyId);
}
