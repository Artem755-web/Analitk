package com.example.Analitik.agent.controller;

import com.example.Analitik.agent.service.FinancialAgentService;
import com.example.Analitik.chat.entity.AiChatMessage;
import com.example.Analitik.chat.service.AiChatService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class FinancialAgentController {

    private final FinancialAgentService financialAgentService;
    private final AiChatService aiChatService;

    @PostMapping("/analyze")
    public ResponseEntity<AgentResponse> analyze(
            @Valid @RequestBody AgentRequest request,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);
        aiChatService.requireCompanyAccess(userId, request.companyId());

        String mode = request.mode() == null || request.mode().isBlank()
                ? "FAST"
                : request.mode().trim().toUpperCase();

        String conversationId = aiChatService.resolveConversationId(
                request.conversationId(),
                userId,
                request.companyId(),
                AiChatService.AGENT
        );

        List<AiChatMessage> previousMessages =
                aiChatService.loadHistory(conversationId, userId);
        String historyContext = aiChatService.formatHistory(previousMessages);

        String answer = financialAgentService.analyze(
                request.message(),
                mode,
                request.companyId(),
                userId,
                historyContext
        );

        aiChatService.saveMessage(
                conversationId, userId, request.companyId(),
                AiChatService.AGENT, "USER", request.message()
        );
        aiChatService.saveMessage(
                conversationId, userId, request.companyId(),
                AiChatService.AGENT, "ASSISTANT", answer
        );

        return ResponseEntity.ok(new AgentResponse(answer, mode, conversationId));
    }

    public record AgentRequest(
            @NotBlank(message = "Повідомлення не може бути порожнім") String message,
            String mode,
            @NotNull(message = "Оберіть компанію") Long companyId,
            String conversationId
    ) {}

    public record AgentResponse(
            String answer,
            String mode,
            String conversationId
    ) {}
}
