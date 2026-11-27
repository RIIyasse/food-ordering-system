package com.ilyasse.foodordering.order.adapter.ai.config

import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor
import org.springframework.ai.openai.OpenAiChatModel
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class AIProviderConfig {

    @Bean("openAIChatClient")
    fun openAIChatClient(openAiChatModel: OpenAiChatModel, simpleLoggerAdvisor: SimpleLoggerAdvisor) : ChatClient {
        return ChatClient.builder(openAiChatModel).defaultAdvisors(simpleLoggerAdvisor).build()
    }
    @Bean
    fun loggerAdvisor() : SimpleLoggerAdvisor = SimpleLoggerAdvisor()
}