package com.example.Analitik.agent.controller;

import com.example.Analitik.chat.service.AiChatService;
import com.example.Analitik.entity.AiAnalysis;
import com.example.Analitik.entity.Type.AiModel;
import com.example.Analitik.entity.Type.AnalysisType;
import com.example.Analitik.repository.AiAnalysisRepository;
import com.example.Analitik.service.AiService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/ai/analyses")
@RequiredArgsConstructor
public class AiAnalysisController {

    private final AiService aiAnalysisService;
    private final AiAnalysisRepository aiAnalysisRepository;
    private final AiChatService aiChatService;

    @PostMapping
    public ResponseEntity<Void> saveAnalysis(
            @Valid @RequestBody SaveAnalysisRequest request,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);
        aiChatService.requireCompanyAccess(userId, request.companyId());

        aiAnalysisService.saveAnalysis(
                request.companyId(),
                userId,
                request.analysisType(),
                request.aiResult(),
                request.aiModel(),
                request.tokenCount()
        );

        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping
    public ResponseEntity<List<AiAnalysisResponse>> getCompanyAnalyses(
            @RequestParam Long companyId,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);
        aiChatService.requireCompanyAccess(userId, companyId);

        List<AiAnalysisResponse> analyses = aiAnalysisRepository
                .findByCompany_IdOrderByCreatedAtDesc(companyId)
                .stream()
                .map(this::toResponse)
                .toList();
        return ResponseEntity.ok(analyses);
    }

    @GetMapping("/{analysisId}")
    public ResponseEntity<AiAnalysisResponse> getAnalysisById(
            @PathVariable Long analysisId,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);

        return aiAnalysisRepository.findById(analysisId)
                .filter(analysis -> {
                    aiChatService.requireCompanyAccess(userId, analysis.getCompany().getId());
                    return true;
                })
                .map(this::toResponse)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private AiAnalysisResponse toResponse(AiAnalysis analysis) {
        return new AiAnalysisResponse(
                analysis.getId(),
                analysis.getAnalysisType(),
                analysis.getAiResult(),
                analysis.getAiModel(),
                analysis.getTokenCount(),
                analysis.getCreatedAt()
        );
    }

    public record SaveAnalysisRequest(
            @NotNull Long companyId,
            @NotNull AnalysisType analysisType,
            @NotBlank String aiResult,
            @NotNull AiModel aiModel,
            Integer tokenCount
    ) {}

    public record AiAnalysisResponse(
            Long id,
            AnalysisType analysisType,
            String aiResult,
            AiModel aiModel,
            Integer tokenCount,
            LocalDateTime createdAt
    ) {}
}
