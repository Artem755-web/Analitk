
package com.example.Analitik.service;

import com.example.Analitik.dto.SubscriptionRequest;
import com.example.Analitik.dto.SubscriptionResponse;

import com.example.Analitik.entity.Company;
import com.example.Analitik.entity.Subscription;
import com.example.Analitik.entity.User;

import com.example.Analitik.entity.Type.SubscriptionStatus;

import com.example.Analitik.repository.CompanyRepository;
import com.example.Analitik.repository.SubscriptionRepository;
import com.example.Analitik.repository.UserRepository;

import jakarta.persistence.EntityNotFoundException;

import lombok.RequiredArgsConstructor;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;


@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;


    // 1. CREATE SUBSCRIPTION

    @Transactional
    public SubscriptionResponse createSubscription(
            Long companyId,
            SubscriptionRequest request) {

        User user = getCurrentUser();

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Company not found!"));

        checkCompanyAccess(user, company);

        if (request.getPlan() == null) {
            throw new IllegalArgumentException("Subscription plan is required!");
        }

        if (subscriptionRepository.findByCompany_IdAndStatus(
                companyId,
                SubscriptionStatus.ACTIVE
        ).isPresent()) {

            throw new IllegalStateException(
                    "Company already has an active subscription!"
            );
        }

        Subscription subscription = new Subscription();

        LocalDateTime startDate = LocalDateTime.now();

        subscription.setCompany(company);
        subscription.setPlan(request.getPlan());
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setCurrency(company.getCurrency().name());
        subscription.setStartDate(startDate);

        // Temporary default: 30-day subscription.
        subscription.setEndDate(startDate.plusDays(30));

        Subscription savedSubscription =
                subscriptionRepository.save(subscription);

        return mapToResponse(savedSubscription);
    }


    // 2. GET SUBSCRIPTION BY ID

    @Transactional(readOnly = true)
    public SubscriptionResponse getSubscriptionById(Long id) {

        User user = getCurrentUser();

        Subscription subscription = subscriptionRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException("Subscription not found!"));

        checkCompanyAccess(user, subscription.getCompany());

        return mapToResponse(subscription);
    }


    // 3. GET SUBSCRIPTION BY COMPANY

    @Transactional(readOnly = true)
    public SubscriptionResponse getSubscriptionByCompany(Long companyId) {

        User user = getCurrentUser();

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Company not found!"));

        checkCompanyAccess(user, company);

        Subscription subscription = subscriptionRepository
                .findFirstByCompany_IdOrderByCreatedAtDesc(companyId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Subscription not found!"));

        return mapToResponse(subscription);
    }


    // 4. UPDATE SUBSCRIPTION

    @Transactional
    public SubscriptionResponse updateSubscription(
            Long id,
            SubscriptionRequest request) {

        User user = getCurrentUser();

        Subscription subscription = subscriptionRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException("Subscription not found!"));

        checkCompanyAccess(user, subscription.getCompany());

        if (subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new IllegalStateException(
                    "Only active subscriptions can be updated!"
            );
        }

        if (request.getPlan() == null) {
            throw new IllegalArgumentException("Subscription plan is required!");
        }

        subscription.setPlan(request.getPlan());

        Subscription updatedSubscription =
                subscriptionRepository.save(subscription);

        return mapToResponse(updatedSubscription);
    }


    // 5. CANCEL SUBSCRIPTION

    @Transactional
    public SubscriptionResponse cancelSubscription(Long id) {

        User user = getCurrentUser();

        Subscription subscription = subscriptionRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException("Subscription not found!"));

        checkCompanyAccess(user, subscription.getCompany());

        if (subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new IllegalStateException(
                    "Subscription is not active!"
            );
        }

        subscription.setStatus(SubscriptionStatus.CANCELED);

        Subscription canceledSubscription =
                subscriptionRepository.save(subscription);

        return mapToResponse(canceledSubscription);
    }


    // 6. CHECK SUBSCRIPTION STATUS

    @Transactional
    public SubscriptionResponse checkSubscriptionStatus(Long companyId) {

        User user = getCurrentUser();

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Company not found!"));

        checkCompanyAccess(user, company);

        Subscription subscription = subscriptionRepository
                .findFirstByCompany_IdOrderByCreatedAtDesc(companyId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Subscription not found!"));

        if (subscription.getStatus() == SubscriptionStatus.ACTIVE
                && subscription.getEndDate() != null
                && LocalDateTime.now().isAfter(subscription.getEndDate())) {

            subscription.setStatus(SubscriptionStatus.EXPIRED);

            subscriptionRepository.save(subscription);
        }

        return mapToResponse(subscription);
    }


    // HELPER METHODS


    private User getCurrentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {

            throw new SecurityException("User is not authenticated!");
        }

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found!"));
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


    private SubscriptionResponse mapToResponse(
            Subscription subscription) {

        SubscriptionResponse response = new SubscriptionResponse();

        response.setId(subscription.getId());
        response.setCompanyId(subscription.getCompany().getId());
        response.setPlan(subscription.getPlan());
        response.setStatus(subscription.getStatus());
        response.setCurrency(subscription.getCurrency());
        response.setStartDate(subscription.getStartDate());
        response.setEndDate(subscription.getEndDate());
        response.setCreateAt(subscription.getCreatedAt());
        response.setUpdatedAt(subscription.getUpdatedAt());

        return response;
    }
}
