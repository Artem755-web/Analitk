
package com.example.Analitik.service;

import com.example.Analitik.dto.CompanyRequest;
import com.example.Analitik.dto.CompanyResponse;
import com.example.Analitik.entity.Company;
import com.example.Analitik.entity.Type.CurrencyType;
import com.example.Analitik.entity.User;
import com.example.Analitik.entity.UserCompanies;
import com.example.Analitik.exception.CompanyNotFoundException;
import com.example.Analitik.exception.UserNotFoundException;
import com.example.Analitik.repository.CompanyRepository;
import com.example.Analitik.repository.UserCompaniesRepository;
import com.example.Analitik.repository.UserRepository;
import lombok.AllArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@AllArgsConstructor
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final UserRepository repository;
    private final UserCompaniesRepository userCompaniesRepository;

    // CREATE COMPANY
    @Transactional
    public CompanyResponse createCompany(CompanyRequest request) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getName().equals("anonymousUser")) {
            throw new AccessDeniedException("User is not authenticated!");
        }

        User user = repository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found!"));

        if (request.getTaxNumber() == null ||
                request.getTaxNumber().isBlank()) {
            throw new IllegalArgumentException(
                    "Tax number cannot be empty!");
        }

        if (companyRepository.existsByTaxNumber(request.getTaxNumber())) {
            throw new IllegalArgumentException(
                    "Company with this taxNumber already exists!");
        }

        if (companyRepository.existsByName(request.getName())) {
            throw new IllegalArgumentException(
                    "Company with this name already exists!");
        }

        Company company = new Company();

        company.setName(request.getName());
        company.setDescription(request.getDescription());
        company.setIndustry(request.getIndustry());
        company.setTaxNumber(request.getTaxNumber());
        company.setCountry(request.getCountry());
        company.setCurrency(CurrencyType.valueOf(request.getCurrency()));

        LocalDateTime now = LocalDateTime.now();
        company.setCreatedAt(now);
        company.setUpdatedAt(now);

        Company savedCompany = companyRepository.save(company);

        UserCompanies userCompany = new UserCompanies();

        userCompany.setUser(user);
        userCompany.setCompany(savedCompany);

        userCompaniesRepository.save(userCompany);

        return CompanyResponse.builder()
                .id(savedCompany.getId())
                .name(savedCompany.getName())
                .description(savedCompany.getDescription())
                .industry(savedCompany.getIndustry())
                .country(savedCompany.getCountry())
                .currency(savedCompany.getCurrency().name())
                .createdAt(savedCompany.getCreatedAt())
                .build();
    }

    // GET COMPANY BY ID
    @Transactional(readOnly = true)
    public CompanyResponse getCompanyById(Long id) {

        Company company = companyRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Company not found!"));

        return CompanyResponse.builder()
                .id(company.getId())
                .name(company.getName())
                .description(company.getDescription())
                .industry(company.getIndustry())
                .country(company.getCountry())
                .currency(company.getCurrency().name())
                .createdAt(company.getCreatedAt())
                .build();
    }

    // GET ALL COMPANIES
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<CompanyResponse> getAllCompanies() {

        List<Company> companies = companyRepository.findAll();

        return companies.stream()
                .map(company -> CompanyResponse.builder()
                        .id(company.getId())
                        .name(company.getName())
                        .description(company.getDescription())
                        .industry(company.getIndustry())
                        .country(company.getCountry())
                        .currency(company.getCurrency().name())
                        .createdAt(company.getCreatedAt())
                        .build())
                .toList();
    }

    // UPDATE COMPANY
    @Transactional
    public CompanyResponse updateCompany(Long id, CompanyRequest request) {

        Company company = companyRepository.findById(id)
                .orElseThrow(() ->
                        new CompanyNotFoundException("Company Not Found!"));

        if (request.getTaxNumber() != null &&
                !request.getTaxNumber().equals(company.getTaxNumber()) &&
                companyRepository.existsByTaxNumber(request.getTaxNumber())) {

            throw new CompanyNotFoundException(
                    "Company with this taxNumber already exists!");
        }

        if (request.getName() != null &&
                !request.getName().equals(company.getName()) &&
                companyRepository.existsByName(request.getName())) {

            throw new IllegalArgumentException(
                    "Company with this name already exists!");
        }

        if (request.getName() != null) {
            company.setName(request.getName());
        }

        if (request.getDescription() != null) {
            company.setDescription(request.getDescription());
        }

        if (request.getIndustry() != null) {
            company.setIndustry(request.getIndustry());
        }

        if (request.getTaxNumber() != null) {
            company.setTaxNumber(request.getTaxNumber());
        }

        if (request.getCountry() != null) {
            company.setCountry(request.getCountry());
        }

        if (request.getCurrency() != null) {
            company.setCurrency(CurrencyType.valueOf(request.getCurrency()));
        }

        company.setUpdatedAt(LocalDateTime.now());

        return CompanyResponse.builder()
                .id(company.getId())
                .name(company.getName())
                .description(company.getDescription())
                .industry(company.getIndustry())
                .country(company.getCountry())
                .currency(company.getCurrency().name())
                .createdAt(company.getCreatedAt())
                .build();
    }

    // DELETE COMPANY
    @Transactional
    public void deleteCompany(Long id) {

        Company company = companyRepository.findById(id)
                .orElseThrow(() ->
                         new CompanyNotFoundException("Company Not Found!"));

        // Do not cascade-delete financial records from an admin action.
        // The company can be deleted only when it has no dependent business data.
        if (!company.getTransactions().isEmpty()
                || !company.getSubscriptions().isEmpty()
                || !company.getCategories().isEmpty()
                || !company.getRecurringExpenses().isEmpty()
                || !company.getAiAnalyses().isEmpty()) {
            throw new IllegalStateException(
                    "Компанію не можна видалити, доки вона містить фінансові дані, категорії, підписки або AI-аналізи."
            );
        }

        userCompaniesRepository.deleteAllByCompany_Id(id);
        companyRepository.delete(company);
    }

    // GET COMPANIES BY USER ID

    @Transactional(readOnly = true)
    public List<CompanyResponse> getCompaniesByUserId(Long userId) {

        User user = repository.findById(userId)
                .orElseThrow(() ->
                        new UserNotFoundException("User not found!")
                );

        List<UserCompanies> userCompanies = user.getUserCompanies();

        if (userCompanies.isEmpty()) {
            throw new CompanyNotFoundException(
                    "User doesn't have any companies!"
            );
        }

        return userCompanies.stream()
                .map(userCompany -> {

                    Company company = userCompany.getCompany();

                    return CompanyResponse.builder()
                            .id(company.getId())
                            .name(company.getName())
                            .description(company.getDescription())
                            .industry(company.getIndustry())
                            .country(company.getCountry())
                            .currency(company.getCurrency().name())
                            .createdAt(company.getCreatedAt())
                            .build();
                })
                .toList();
    }


    // ADD USER TO COMPANY
    @Transactional
    public void addUserToCompany(Long companyId, Long userId) {

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new UserNotFoundException("Company not found!"));

        User user = repository.findById(userId)
                .orElseThrow(() ->
                        new UserNotFoundException("User not found!"));

        boolean alreadyBelongs = user.getUserCompanies().stream()
                .anyMatch(userCompany ->
                        userCompany.getCompany().getId().equals(companyId)
                );

        if (alreadyBelongs) {
            throw new IllegalArgumentException(
                    "User already belongs to this company!");
        }

        UserCompanies userCompany = new UserCompanies();
        userCompany.setUser(user);
        userCompany.setCompany(company);

        user.getUserCompanies().add(userCompany);

        repository.save(user);
    }
}
