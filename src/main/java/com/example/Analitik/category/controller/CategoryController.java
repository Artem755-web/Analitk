package com.example.Analitik.category.controller;

import com.example.Analitik.chat.service.AiChatService;
import com.example.Analitik.entity.Category;
import com.example.Analitik.entity.Company;
import com.example.Analitik.entity.Type.categoryType;
import com.example.Analitik.repository.CategoryRepository;
import com.example.Analitik.repository.CompanyRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryRepository categoryRepository;
    private final CompanyRepository companyRepository;
    private final AiChatService aiChatService;

    @GetMapping("/company/{companyId}")
    public ResponseEntity<List<CategoryResponse>> getCompanyCategories(
            @PathVariable Long companyId,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);
        aiChatService.requireCompanyAccess(userId, companyId);

        List<CategoryResponse> categories = categoryRepository
                .findAllByCompany_IdOrderByNameAsc(companyId)
                .stream()
                .map(CategoryResponse::from)
                .toList();
        return ResponseEntity.ok(categories);
    }

    @PostMapping("/company/{companyId}")
    public ResponseEntity<CategoryResponse> createCompanyCategory(
            @PathVariable Long companyId,
            @Valid @RequestBody CategoryRequest request,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);
        aiChatService.requireCompanyAccess(userId, companyId);

        if (categoryRepository.findByCompany_IdAndType(companyId, request.type()).isPresent()) {
            throw new IllegalStateException("Категорія цього типу вже існує в компанії.");
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Компанію не знайдено."));

        Category category = new Category();
        category.setCompany(company);
        category.setName(request.name().trim());
        category.setDescription(request.description() == null ? null : request.description().trim());
        category.setType(request.type());
        category.setColor(request.color());

        Category saved = categoryRepository.save(category);
        return ResponseEntity.status(HttpStatus.CREATED).body(CategoryResponse.from(saved));
    }

    public record CategoryRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 255) String description,
            @NotNull categoryType type,
            @Size(max = 20) String color
    ) {}

    public record CategoryResponse(
            Long id,
            String name,
            String description,
            categoryType type,
            String color
    ) {
        static CategoryResponse from(Category category) {
            return new CategoryResponse(category.getId(), category.getName(),
                    category.getDescription(), category.getType(), category.getColor());
        }
    }
}
