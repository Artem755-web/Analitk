
package com.example.Analitik.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    @Bean
    @Qualifier("OpenAI")
    public ChatClient openAIChatClient(OpenAiChatModel model) {

        return ChatClient.builder(model)
                .defaultSystem("""
                    You are a fast financial assistant.
                    Analyze financial data and provide
                    concise and accurate answers.
                    Do not invent financial data.
                    """)
                .build();
    }

    @Bean
    @Qualifier("GeminiAI")
    public ChatClient geminiAIClient(GoogleGenAiChatModel model) {

        return ChatClient.builder(model)
                .defaultSystem("""
                    You are a fast financial assistant.
                    Analyze financial data and provide
                    concise and accurate answers.
                    Do not invent financial data.
                    """)
                .build();
    }
}
