
package com.example.Analitik.controller;

import com.example.Analitik.dto.TransactionRequestDto;
import com.example.Analitik.dto.TransactionResponse;
import com.example.Analitik.entity.Type.TransactionType;
import com.example.Analitik.service.TransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    // Створити транзакцію
    @PostMapping
    public ResponseEntity<TransactionResponse> createTransaction(
            @Valid @RequestBody TransactionRequestDto request
    ) {
        TransactionResponse response =
                transactionService.createTransaction(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Отримати транзакцію за ID
    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponse> getTransactionById(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                transactionService.getTransactionById(id)
        );
    }

    // Отримати всі транзакції компанії
    @GetMapping("/company/{companyId}")
    public ResponseEntity<List<TransactionResponse>> getAllTransactions(
            @PathVariable Long companyId
    ) {
        return ResponseEntity.ok(
                transactionService.getAllTransactions(companyId)
        );
    }

    // Отримати транзакції за типом
    @GetMapping("/company/{companyId}/type/{type}")
    public ResponseEntity<List<TransactionResponse>> getTransactionsByType(
            @PathVariable Long companyId,
            @PathVariable TransactionType type
    ) {
        return ResponseEntity.ok(
                transactionService.getTransactionsByType(companyId, type)
        );
    }

    // Оновити транзакцію
    @PutMapping("/{id}")
    public ResponseEntity<TransactionResponse> updateTransaction(
            @PathVariable Long id,
            @Valid @RequestBody TransactionRequestDto request
    ) {
        return ResponseEntity.ok(
                transactionService.updateTransaction(id, request)
        );
    }

    // Видалити транзакцію
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTransaction(
            @PathVariable Long id
    ) {
        transactionService.deleteTransaction(id);

        return ResponseEntity.noContent().build();
    }
}
