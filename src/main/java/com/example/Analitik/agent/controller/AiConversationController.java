package com.example.Analitik.agent.controller;

import com.example.Analitik.chat.entity.AiChatMessage;
import com.example.Analitik.chat.service.AiChatService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/agent/conversations")
@RequiredArgsConstructor
public class AiConversationController {

    private final AiChatService aiChatService;

    @PostMapping
    public ResponseEntity<ConversationResponse> createConversation(
            @Valid @RequestBody CreateConversationRequest request,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);
        aiChatService.requireCompanyAccess(userId, request.companyId());
        String chatType = aiChatService.normalizeChatType(request.chatType());
        String conversationId = aiChatService.createConversationId(
                userId,
                request.companyId(),
                chatType
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ConversationResponse(conversationId));
    }

    @GetMapping
    public ResponseEntity<List<String>> getConversations(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String chatType,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);
        if (companyId != null) {
            aiChatService.requireCompanyAccess(userId, companyId);
        }
        return ResponseEntity.ok(
                aiChatService.listConversationIds(userId, companyId, chatType)
        );
    }

    @GetMapping("/{conversationId}")
    public ResponseEntity<List<MessageResponse>> getConversation(
            @PathVariable String conversationId,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);
        List<MessageResponse> messages = aiChatService
                .loadHistory(conversationId, userId)
                .stream()
                .map(this::toResponse)
                .toList();
        return ResponseEntity.ok(messages);
    }

    @DeleteMapping("/{conversationId}")
    public ResponseEntity<Void> deleteConversation(
            @PathVariable String conversationId,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);
        aiChatService.deleteConversation(conversationId, userId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAllConversations(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String chatType,
            Authentication authentication
    ) {
        Long userId = aiChatService.requireUserId(authentication);
        if (companyId != null) {
            aiChatService.requireCompanyAccess(userId, companyId);
        }
        aiChatService.deleteConversations(userId, companyId, chatType);
        return ResponseEntity.noContent().build();
    }

    private MessageResponse toResponse(AiChatMessage message) {
        return new MessageResponse(
                message.getId(),
                message.getRole().toLowerCase(),
                message.getContent(),
                message.getCreatedAt()
        );
    }

    public record CreateConversationRequest(
            @NotNull Long companyId,
            @NotNull String chatType
    ) {}

    public record ConversationResponse(String conversationId) {}

    public record MessageResponse(
            Long id,
            String role,
            String content,
            LocalDateTime createdAt
    ) {}
}
