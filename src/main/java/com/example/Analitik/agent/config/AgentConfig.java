package com.example.Analitik.agent.config;

import com.example.Analitik.agent.tools.AnalysisTools;
import com.example.Analitik.agent.tools.FinancialDataTools;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class AgentConfig {

    private final FinancialDataTools financialDataTools;
    private final AnalysisTools analysisTools;

    /**
     * Advanced financial AI agent based on OpenAI.
     * Has access to financial data and analytical tools.
     */
    @Bean("openAiAgentChatClient")
    public ChatClient openAiAgentChatClient(
            @Qualifier("OpenAI") ChatClient openAI
    ) {

        return openAI.mutate()
                .defaultSystem("""
                    Ти — фінансовий AI-агент Analitik. Відповідай українською,
                    якщо користувач пише українською. Для загальних понять
                    (визначення, пояснення різниці, формули) відповідай одразу,
                    не викликаючи інструменти без потреби. Для питань про цифри
                    компанії використовуй тільки необхідні інструменти й дані
                    поточної компанії. Не повторюй один і той самий виклик.
                    Спочатку дай коротку відповідь, потім за потреби пояснення.
                    Не вигадуй фінансових показників.
                    """)
                .defaultTools(
                        financialDataTools,
                        analysisTools
                )
                .build();
    }

    /**
     * Fast financial AI agent based on Gemini.
     * Has access to the same financial tools.
     */
    @Bean("geminiAgentChatClient")
    public ChatClient geminiAgentChatClient(
            @Qualifier("GeminiAI") ChatClient geminiAI
    ) {

        return geminiAI.mutate()
                .defaultSystem("""
                    Ти — швидкий фінансовий AI-агент Analitik. Відповідай
                    українською, якщо користувач пише українською. На загальні
                    питання відповідай без інструментів. Для аналізу компанії
                    викликай лише необхідні інструменти, не повторюй однакові
                    виклики та використовуй тільки дані компанії з контексту.
                    Будь стислим, точним і не вигадуй цифр.
                    """)
                .defaultTools(
                        financialDataTools,
                        analysisTools
                )
                .build();
    }
}
