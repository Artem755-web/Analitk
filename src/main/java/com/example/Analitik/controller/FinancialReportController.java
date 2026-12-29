
package com.example.Analitik.controller;

import com.example.Analitik.dto.FinancialReportRequest;
import com.example.Analitik.dto.FinancialReportResponse;
import com.example.Analitik.dto.CompanyResponse;
import com.example.Analitik.dto.UserResponse;
import com.example.Analitik.service.CompanyService;
import com.example.Analitik.service.FinancialReportService;
import com.example.Analitik.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class FinancialReportController {

    private final FinancialReportService financialReportService;
    private final CompanyService companyService;
    private final UserService userService;

    // Створити фінансовий звіт
    @PostMapping("/{companyId}")
    public ResponseEntity<FinancialReportResponse> generateReport(
            @PathVariable Long companyId,
            @RequestBody FinancialReportRequest request,
            Authentication authentication
    ) {
        verifyCompanyAccess(companyId, authentication);

        if (request.getCreatedAt() == null ||
                request.getEndDate() == null) {
            return ResponseEntity.badRequest().build();
        }

        if (request.getCreatedAt().isAfter(request.getEndDate())) {
            return ResponseEntity.badRequest().build();
        }

        return ResponseEntity.ok(
                financialReportService.generateReport(companyId, request)
        );
    }

    // Порівняти поточний і попередній періоди
    @PostMapping("/{companyId}/comparison")
    public ResponseEntity<List<FinancialReportResponse>> generateComparisonReport(
            @PathVariable Long companyId,
            @RequestBody FinancialReportRequest request,
            Authentication authentication
    ) {
        verifyCompanyAccess(companyId, authentication);

        if (request.getCreatedAt() == null ||
                request.getEndDate() == null) {
            return ResponseEntity.badRequest().build();
        }

        if (request.getCreatedAt().isAfter(request.getEndDate())) {
            return ResponseEntity.badRequest().build();
        }

        return ResponseEntity.ok(
                financialReportService.generateComparisonReport(
                        companyId,
                        request
                )
        );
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
