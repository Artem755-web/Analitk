package com.example.Analitik.chat.service;

import com.example.Analitik.chat.entity.AiChatMessage;
import com.example.Analitik.chat.repository.AiChatMessageRepository;
import com.example.Analitik.config.CustomUserDetails;
import com.example.Analitik.entity.Company;
import com.example.Analitik.entity.User;
import com.example.Analitik.repository.CompanyRepository;
import com.example.Analitik.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AiChatService {

    public static final String ASSISTANT = "ASSISTANT";
    public static final String AGENT = "AGENT";

    private final AiChatMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;

    public Long requireUserId(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            throw new AccessDeniedException("Для використання AI-чату потрібно увійти в Analitik.");
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof CustomUserDetails customUserDetails) {
            return customUserDetails.getUserId();
        }

        String email = principal instanceof UserDetails userDetails
                ? userDetails.getUsername()
                : authentication.getName();

        return userRepository.findByEmail(email)
                .map(User::getId)
                .orElseThrow(() -> new AccessDeniedException("Не вдалося визначити користувача."));
    }

    public void requireCompanyAccess(Long userId, Long companyId) {
        if (companyId == null) {
            throw new IllegalArgumentException("Спочатку оберіть компанію.");
        }

        if (!userRepository.existsByIdAndCompany_Id(userId, companyId)) {
            throw new AccessDeniedException("У вас немає доступу до цієї компанії.");
        }
    }

    public String normalizeChatType(String chatType) {
        if (chatType == null) {
            throw new IllegalArgumentException("Тип чату обов'язковий.");
        }
        String normalized = chatType.trim().toUpperCase(Locale.ROOT);
        if (!ASSISTANT.equals(normalized) && !AGENT.equals(normalized)) {
            throw new IllegalArgumentException("Невідомий тип чату. Доступні ASSISTANT та AGENT.");
        }
        return normalized;
    }

    public String createConversationId(Long userId, Long companyId, String chatType) {
        return userId + ":" + companyId + ":" + normalizeChatType(chatType) + ":" + UUID.randomUUID();
    }

    public String resolveConversationId(
            String requestedConversationId,
            Long userId,
            Long companyId,
            String chatType
    ) {
        String normalizedType = normalizeChatType(chatType);
        if (requestedConversationId == null || requestedConversationId.isBlank()) {
            return createConversationId(userId, companyId, normalizedType);
        }

        String expectedPrefix = userId + ":" + companyId + ":" + normalizedType + ":";
        if (!requestedConversationId.startsWith(expectedPrefix)) {
            throw new AccessDeniedException("Цей діалог не належить поточному користувачу або компанії.");
        }
        return requestedConversationId;
    }

    public List<AiChatMessage> loadHistory(String conversationId, Long userId) {
        requireConversationOwner(conversationId, userId);
        return messageRepository.findByConversationIdAndUser_IdOrderByCreatedAtAsc(
                conversationId,
                userId
        );
    }

    @Transactional
    public void saveMessage(
            String conversationId,
            Long userId,
            Long companyId,
            String chatType,
            String role,
            String content
    ) {
        if (content == null || content.isBlank()) {
            return;
        }

        String normalizedType = normalizeChatType(chatType);
        if (!"USER".equals(role) && !"ASSISTANT".equals(role)) {
            throw new IllegalArgumentException("Невідома роль повідомлення.");
        }
        resolveConversationId(conversationId, userId, companyId, normalizedType);

        User user = userRepository.getReferenceById(userId);
        Company company = companyRepository.getReferenceById(companyId);

        AiChatMessage message = new AiChatMessage();
        message.setConversationId(conversationId);
        message.setUser(user);
        message.setCompany(company);
        message.setChatType(normalizedType);
        message.setRole(role);
        message.setContent(content.trim());
        messageRepository.save(message);
    }

    public String formatHistory(List<AiChatMessage> history) {
        if (history == null || history.isEmpty()) {
            return "";
        }

        return history.stream()
                .skip(Math.max(0, history.size() - 8L))
                .map(message -> {
                    String content = message.getContent() == null ? "" : message.getContent();
                    if (content.length() > 1500) {
                        content = content.substring(0, 1500) + "… [повідомлення скорочено]";
                    }
                    return ("USER".equals(message.getRole()) ? "Користувач" : "AI")
                            + ": " + content;
                })
                .collect(Collectors.joining("\n"));
    }

    @Transactional(readOnly = true)
    public List<String> listConversationIds(Long userId, Long companyId, String chatType) {
        String normalizedType = chatType == null ? null : normalizeChatType(chatType);
        return messageRepository.findByUser_IdOrderByCreatedAtDesc(userId).stream()
                .filter(message -> companyId == null || message.getCompany().getId().equals(companyId))
                .filter(message -> normalizedType == null || normalizedType.equals(message.getChatType()))
                .map(AiChatMessage::getConversationId)
                .distinct()
                .toList();
    }

    @Transactional
    public void deleteConversation(String conversationId, Long userId) {
        requireConversationOwner(conversationId, userId);
        messageRepository.deleteByConversationIdAndUser_Id(conversationId, userId);
    }

    @Transactional
    public void deleteConversations(Long userId, Long companyId, String chatType) {
        String normalizedType = chatType == null ? null : normalizeChatType(chatType);
        List<String> ids = listConversationIds(userId, companyId, normalizedType);
        ids.forEach(id -> messageRepository.deleteByConversationIdAndUser_Id(id, userId));
    }

    private void requireConversationOwner(String conversationId, Long userId) {
        if (conversationId == null) {
            throw new AccessDeniedException("Цей діалог недоступний.");
        }

        String[] parts = conversationId.split(":", 4);
        if (parts.length != 4 || !String.valueOf(userId).equals(parts[0])) {
            throw new AccessDeniedException("Цей діалог недоступний.");
        }

        try {
            Long companyId = Long.valueOf(parts[1]);
            normalizeChatType(parts[2]);
            requireCompanyAccess(userId, companyId);
        } catch (NumberFormatException exception) {
            throw new AccessDeniedException("Цей діалог недоступний.");
        }
    }
}
