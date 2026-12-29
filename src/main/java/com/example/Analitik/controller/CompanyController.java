
package com.example.Analitik.controller;

import com.example.Analitik.dto.CompanyRequest;
import com.example.Analitik.dto.CompanyResponse;
import com.example.Analitik.dto.UserResponse;
import com.example.Analitik.service.CompanyService;
import com.example.Analitik.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class CompanyController {

    private final CompanyService companyService;
    private final UserService userService;

    // Створити компанію
    @PostMapping("/api/companies")
    public ResponseEntity<CompanyResponse> createCompany(
            @RequestBody CompanyRequest request
    ) {
        CompanyResponse response =
                companyService.createCompany(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Отримати власні компанії
    @GetMapping("/api/companies/my")
    public ResponseEntity<List<CompanyResponse>> getMyCompanies(
            Authentication authentication
    ) {
        UserResponse user = userService.getUserByEmail(
                authentication.getName()
        );

        return ResponseEntity.ok(
                companyService.getCompaniesByUserId(user.getId())
        );
    }

    // Отримати конкретну компанію
    @GetMapping("/api/companies/{id}")
    public ResponseEntity<CompanyResponse> getCompanyById(
            @PathVariable Long id,
            Authentication authentication
    ) {
        verifyCompanyAccess(id, authentication);

        return ResponseEntity.ok(
                companyService.getCompanyById(id)
        );
    }

    // Отримати всі компанії (адміністратор)
    @GetMapping("/api/admin/companies")
    public ResponseEntity<List<CompanyResponse>> getAllCompanies() {
        return ResponseEntity.ok(
                companyService.getAllCompanies()
        );
    }

    // Оновити компанію (адміністратор)
    @PutMapping("/api/admin/companies/{id}")
    public ResponseEntity<CompanyResponse> updateCompany(
            @PathVariable Long id,
            @RequestBody CompanyRequest request
    ) {
        return ResponseEntity.ok(
                companyService.updateCompany(id, request)
        );
    }

    // Видалити компанію (адміністратор)
    @DeleteMapping("/api/admin/companies/{id}")
    public ResponseEntity<Void> deleteCompany(
            @PathVariable Long id
    ) {
        companyService.deleteCompany(id);

        return ResponseEntity.noContent().build();
    }

    // Додати користувача до компанії (адміністратор)
    @PostMapping("/api/admin/companies/{companyId}/users/{userId}")
    public ResponseEntity<Void> addUserToCompany(
            @PathVariable Long companyId,
            @PathVariable Long userId
    ) {
        companyService.addUserToCompany(companyId, userId);

        return ResponseEntity.ok().build();
    }

    private void verifyCompanyAccess(
            Long companyId,
            Authentication authentication
    ) {
        UserResponse user = userService.getUserByEmail(
                authentication.getName()
        );

        List<CompanyResponse> companies =
                companyService.getCompaniesByUserId(user.getId());

        boolean hasAccess = companies.stream()
                .anyMatch(company -> company.getId().equals(companyId));

        if (!hasAccess) {
            throw new AccessDeniedException(
                    "You do not have access to this company"
            );
        }
    }
}
