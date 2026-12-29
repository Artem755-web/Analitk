package com.example.Analitik.agent.service;

import com.example.Analitik.exception.ai.AiProviderException;

import com.example.Analitik.repository.UserRepository;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

@Service
@Slf4j
public class FinancialAgentService {

    private final UserRepository userRepository;
    private final ChatClient openAiAgentChatClient;
    private final ChatClient geminiAgentChatClient;

    public FinancialAgentService(
            UserRepository userRepository,
            @Qualifier("openAiAgentChatClient") ChatClient openAiAgentChatClient,
            @Qualifier("geminiAgentChatClient") ChatClient geminiAgentChatClient
    ) {
        this.userRepository = userRepository;
        this.openAiAgentChatClient = openAiAgentChatClient;
        this.geminiAgentChatClient = geminiAgentChatClient;
    }

    public String analyze(
            String message,
            String mode,
            Long companyId,
            Long userId,
            String conversationHistory
    ) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Повідомлення не може бути порожнім.");
        }
        if (companyId == null || userId == null) {
            throw new IllegalArgumentException("Не вдалося визначити користувача або компанію.");
        }
        if (!userRepository.existsByIdAndCompany_Id(userId, companyId)) {
            throw new AccessDeniedException("У вас немає доступу до цієї компанії.");
        }

        ChatClient selectedClient = selectModel(mode);
        String prompt = conversationHistory == null || conversationHistory.isBlank()
                ? message
                : """
                    Попередня історія цього діалогу. Використовуй її як контекст,
                    але виконуй саме поточне повідомлення користувача:

                    %s

                    Поточне повідомлення:
                    %s
                    """.formatted(conversationHistory, message);

        try {
            String response = selectedClient.prompt()
                    .user(prompt)
                    .toolContext(Map.of("companyId", companyId))
                    .call()
                    .content();

            if (response == null || response.isBlank()) {
                throw new IllegalStateException("AI-агент повернув порожню відповідь.");
            }
            return response;
        } catch (Exception exception) {
            log.error("AI Agent provider call failed. mode={}, companyId={}", mode, companyId, exception);
            throw new AiProviderException(
                    "AI Agent не отримав відповідь від AI-провайдера. Перевір модель, API-ключ і журнал сервера.",
                    exception
            );
        }
    }

    private ChatClient selectModel(String mode) {
        if (mode == null || mode.isBlank()) {
            return geminiAgentChatClient;
        }

        return switch (mode.trim().toUpperCase()) {
            case "SMART" -> openAiAgentChatClient;
            case "FAST" -> geminiAgentChatClient;
            default -> throw new IllegalArgumentException(
                    "Невідома модель AI. Доступні SMART та FAST."
            );
        };
    }
}
