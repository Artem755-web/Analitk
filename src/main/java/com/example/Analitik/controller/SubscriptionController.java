
package com.example.Analitik.controller;

import com.example.Analitik.dto.SubscriptionRequest;
import com.example.Analitik.dto.SubscriptionResponse;
import com.example.Analitik.service.SubscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @PostMapping("/company/{companyId}")
    public ResponseEntity<SubscriptionResponse> createSubscription(
            @PathVariable Long companyId,
            @Valid @RequestBody SubscriptionRequest request
    ) {
        SubscriptionResponse response =
                subscriptionService.createSubscription(companyId, request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Отримати підписку за ID
    @GetMapping("/{id}")
    public ResponseEntity<SubscriptionResponse> getSubscriptionById(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                subscriptionService.getSubscriptionById(id)
        );
    }

    // Отримати підписку компанії
    @GetMapping("/company/{companyId}")
    public ResponseEntity<SubscriptionResponse> getSubscriptionByCompany(
            @PathVariable Long companyId
    ) {
        return ResponseEntity.ok(
                subscriptionService.getSubscriptionByCompany(companyId)
        );
    }

    // Оновити план підписки
    @PutMapping("/{id}")
    public ResponseEntity<SubscriptionResponse> updateSubscription(
            @PathVariable Long id,
            @Valid @RequestBody SubscriptionRequest request
    ) {
        return ResponseEntity.ok(
                subscriptionService.updateSubscription(id, request)
        );
    }

    // Скасувати підписку
    @DeleteMapping("/{id}")
    public ResponseEntity<SubscriptionResponse> cancelSubscription(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                subscriptionService.cancelSubscription(id)
        );
    }

    // Перевірити статус підписки компанії
    @GetMapping("/company/{companyId}/status")
    public ResponseEntity<SubscriptionResponse> checkSubscriptionStatus(
            @PathVariable Long companyId
    ) {
        return ResponseEntity.ok(
                subscriptionService.checkSubscriptionStatus(companyId)
        );
    }
}
