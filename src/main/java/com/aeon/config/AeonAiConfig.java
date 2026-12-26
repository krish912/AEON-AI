package com.aeon.config;

import org.jetbrains.annotations.NotNull;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AeonAiConfig {

    @Bean
    @Qualifier("fastChatClient")
    public ChatClient fastChatClient(@NotNull ChatClient.Builder builder) {
        return builder.clone()
                .defaultOptions(GoogleGenAiChatOptions.builder()
                        .model("gemini-3.5-flash-lite")
                        .temperature(0.2))
                .build();
    }

    @Bean
    @Qualifier("verifierChatClient")
    public ChatClient verifierChatClient(@NotNull ChatClient.Builder builder) {
        return builder.clone()
                .defaultOptions(GoogleGenAiChatOptions.builder()
                        .model("gemini-3.5-flash")
                        .temperature(0.0))
                .build();
    }
}
