package com.ilyasse.foodordering.order.ai.config

import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.openai.OpenAiChatModel
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class AIProviderConfig {

    @Bean("openAIChatClient")
    fun openAIChatClient(openAiChatModel: OpenAiChatModel) : ChatClient = ChatClient.builder(openAiChatModel).build()
}