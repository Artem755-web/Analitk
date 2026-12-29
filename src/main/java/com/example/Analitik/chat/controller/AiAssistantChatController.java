package com.example.Analitik.chat.controller;

import com.example.Analitik.chat.entity.AiChatMessage;
import com.example.Analitik.chat.service.AiChatService;
import com.example.Analitik.dto.FinancialReportRequest;
import com.example.Analitik.service.AiService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/ai/assistant")
@RequiredArgsConstructor
public class AiAssistantChatController {

    private final AiService aiService;
    private final AiChatService aiChatService;

    @PostMapping("/chat")
    public ResponseEntity<AssistantChatResponse> chat(
            @Valid @RequestBody AssistantChatRequest request,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);
        aiChatService.requireCompanyAccess(userId, request.companyId());

        String conversationId = aiChatService.resolveConversationId(
                request.conversationId(),
                userId,
                request.companyId(),
                AiChatService.ASSISTANT
        );

        List<AiChatMessage> previousMessages =
                aiChatService.loadHistory(conversationId, userId);

        LocalDate endDate = request.endDate() != null
                ? request.endDate()
                : LocalDate.now();
        LocalDate startDate = request.startDate() != null
                ? request.startDate()
                : endDate.withDayOfMonth(1);

        if (startDate.isAfter(endDate)) {
            return ResponseEntity.badRequest().build();
        }

        FinancialReportRequest reportRequest = new FinancialReportRequest();
        reportRequest.setPeriod("CUSTOM");
        reportRequest.setCreatedAt(startDate.atStartOfDay());
        reportRequest.setEndDate(endDate.atTime(LocalTime.MAX));

        String historyContext = aiChatService.formatHistory(previousMessages);
        String questionForAi = historyContext.isBlank()
                ? request.question()
                : "Попередня історія діалогу (використовуй її лише як контекст):\n"
                + historyContext
                + "\n\nПоточне запитання користувача:\n"
                + request.question();

        String answer = aiService.askFinancialQuestion(
                request.companyId(),
                userId,
                reportRequest,
                questionForAi
        );

        aiChatService.saveMessage(
                conversationId, userId, request.companyId(),
                AiChatService.ASSISTANT, "USER", request.question()
        );
        aiChatService.saveMessage(
                conversationId, userId, request.companyId(),
                AiChatService.ASSISTANT, "ASSISTANT", answer
        );

        return ResponseEntity.ok(new AssistantChatResponse(answer, conversationId));
    }

    public record AssistantChatRequest(
            @NotNull Long companyId,
            @NotBlank String question,
            String conversationId,
            LocalDate startDate,
            LocalDate endDate
    ) {}

    public record AssistantChatResponse(
            String answer,
            String conversationId
    ) {}
}

