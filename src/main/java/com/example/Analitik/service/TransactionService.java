
package com.example.Analitik.service;

import com.example.Analitik.dto.CompanyRequest;
import com.example.Analitik.dto.TransactionRequestDto;
import com.example.Analitik.dto.TransactionResponse;
import com.example.Analitik.entity.Category;
import com.example.Analitik.entity.Company;
import com.example.Analitik.entity.Transaction;
import com.example.Analitik.entity.User;
import com.example.Analitik.entity.Type.TransactionType;
import com.example.Analitik.exception.TransactionException;
import com.example.Analitik.repository.CategoryRepository;
import com.example.Analitik.repository.CompanyRepository;
import com.example.Analitik.repository.TransactionRepository;
import com.example.Analitik.repository.UserRepository;
import com.example.Analitik.kafka.event.TransactionCreatedEvent;
import com.example.Analitik.kafka.producer.TransactionEventProducer;
import java.time.LocalDateTime;
import jakarta.persistence.EntityNotFoundException;

import lombok.RequiredArgsConstructor;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionEventProducer transactionEventProducer;
    private final ApplicationEventPublisher eventPublisher;

    // 1. CREATE TRANSACTION

    @Transactional
    public TransactionResponse createTransaction(TransactionRequestDto request) {

        User user = getCurrentUser();

        if (request.getAmount() == null ||
                request.getAmount().signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero!");
        }

        if (request.getCurrency() == null || request.getType() == null) {
            throw new IllegalArgumentException("Currency and transaction type are required!");
        }

        Company company = companyRepository.findById(request.getCompanyId())
                .orElseThrow(() -> new TransactionException("Company not found!"));

        checkCompanyAccess(user, company);

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new EntityNotFoundException("Category not found!"));

        checkCategoryAccess(category, company);

        Transaction transaction = new Transaction();

        transaction.setCompany(company);
        transaction.setCategory(category);
        transaction.setAmount(request.getAmount());
        transaction.setCurrency(request.getCurrency());
        transaction.setType(request.getType());
        transaction.setDescription(request.getDescription());
        transaction.setTransactionDate(request.getTransactionDate());

        Transaction savedTransaction = transactionRepository.save(transaction);
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                savedTransaction.getId(),
                company.getId(),
                savedTransaction.getAmount(),
                savedTransaction.getCurrency(),
                savedTransaction.getType().name(),
                LocalDateTime.now()
        );

        transactionEventProducer.send(event);
        eventPublisher.publishEvent(new com.example.Analitik.redis.CacheInvalidationService.TransactionChangedEvent(company.getId()));
        return mapToResponse(savedTransaction);
    }


    // 2. GET TRANSACTION BY ID

    @Transactional(readOnly = true)
    public TransactionResponse getTransactionById(Long id) {

        User user = getCurrentUser();

        Transaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Transaction not found!"));

        checkCompanyAccess(user, transaction.getCompany());

        return mapToResponse(transaction);
    }


    // 3. GET ALL TRANSACTIONS

    @Transactional(readOnly = true)
    public List<TransactionResponse> getAllTransactions(Long companyId) {

        User user = getCurrentUser();

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new EntityNotFoundException("Company not found!"));

        checkCompanyAccess(user, company);

        List<Transaction> transactions =
                transactionRepository.findByCompany_Id(companyId);

        return transactions.stream()
                .map(this::mapToResponse)
                .toList();
    }


    // 4. UPDATE TRANSACTION

    @Transactional
    public TransactionResponse updateTransaction(
            Long id,
            TransactionRequestDto request) {

        User user = getCurrentUser();

        Transaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Transaction not found!"));

        Company company = transaction.getCompany();

        checkCompanyAccess(user, company);

        if (!company.getId().equals(request.getCompanyId())) {
            throw new IllegalArgumentException(
                    "Moving transactions between companies is not allowed!"
            );
        }

        if (request.getAmount() == null ||
                request.getAmount().signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero!");
        }

        if (request.getCurrency() == null || request.getType() == null) {
            throw new IllegalArgumentException("Currency and type are required!");
        }

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new EntityNotFoundException("Category not found!"));

        checkCategoryAccess(category, company);

        transaction.setAmount(request.getAmount());
        transaction.setCurrency(request.getCurrency());
        transaction.setType(request.getType());
        transaction.setDescription(request.getDescription());
        transaction.setTransactionDate(request.getTransactionDate());
        transaction.setCategory(category);

        Transaction updatedTransaction = transactionRepository.save(transaction);
        eventPublisher.publishEvent(new com.example.Analitik.redis.CacheInvalidationService.TransactionChangedEvent(company.getId()));

        return mapToResponse(updatedTransaction);
    }


    // 5. DELETE TRANSACTION

    @Transactional
    public void deleteTransaction(Long id) {

        User user = getCurrentUser();

        Transaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Transaction not found!"));

        checkCompanyAccess(user, transaction.getCompany());

        Long companyId = transaction.getCompany().getId();
        transactionRepository.delete(transaction);
        eventPublisher.publishEvent(new com.example.Analitik.redis.CacheInvalidationService.TransactionChangedEvent(companyId));
    }


    // 6. GET TRANSACTIONS BY TYPE

    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactionsByType(
            Long companyId,
            TransactionType type) {

        User user = getCurrentUser();

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new EntityNotFoundException("Company not found!"));

        checkCompanyAccess(user, company);

        if (type == null) {
            throw new IllegalArgumentException("Transaction type is required!");
        }

        List<Transaction> transactions =
                transactionRepository.findByCompany_IdAndType(companyId, type);

        return transactions.stream()
                .map(this::mapToResponse)
                .toList();
    }



    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactionsByDateRange(CompanyRequest request, TransactionRequestDto requestDto) {

        User user = getCurrentUser();

        if (requestDto.getStartDate() == null || requestDto.getEndDate() == null) {
            throw new IllegalArgumentException("Dates cannot be null!");
        }

        if (requestDto.getStartDate().isAfter(requestDto.getEndDate())) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date!"
            );
        }

        Company company = companyRepository.findById(request.getId())
                .orElseThrow(() -> new EntityNotFoundException("Company not found!"));

        checkCompanyAccess(user, company);

        List<Transaction> transactions =
                transactionRepository.findByCompany_IdAndTransactionDateBetween(
                        request.getId(),
                        requestDto.getStartDate(),
                        requestDto.getEndDate()
                );

        return transactions.stream()
                .map(this::mapToResponse)
                .toList();
    }


    // HELPER METHODS

    private User getCurrentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken) {

            throw new SecurityException("User is not authenticated!");
        }

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new EntityNotFoundException("User not found!"));
    }


    private void checkCompanyAccess(User user, Company company) {

        boolean hasAccess = user.getUserCompanies().stream()
                .anyMatch(userCompany ->
                        userCompany.getCompany().getId().equals(company.getId())
                );

        if (!hasAccess) {
            throw new AccessDeniedException(
                    "You do not have access to this company!"
            );
        }
    }


    private void checkCategoryAccess(Category category, Company company) {

        if (category.getCompany() == null ||
                !category.getCompany().getId().equals(company.getId())) {

            throw new SecurityException(
                    "Category does not belong to this company!"
            );
        }
    }


    private TransactionResponse mapToResponse(Transaction transaction) {

        TransactionResponse response = new TransactionResponse();

        response.setId(transaction.getId());
        response.setAmount(transaction.getAmount());
        response.setDescription(transaction.getDescription());
        response.setType(transaction.getType());
        response.setDate(transaction.getTransactionDate());
        response.setCategoryId(transaction.getCategory().getId());
        response.setCategoryName(transaction.getCategory().getName());
        response.setCreatedAt(transaction.getCreatedAt());

        return response;
    }
}
