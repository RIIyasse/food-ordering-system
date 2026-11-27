package com.ilyasse.foodordering.order.adapter.ai.interpreter.adapter

import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.order.adapter.ai.exception.AIOrderNoteInterpreterException
import com.ilyasse.foodordering.order.application.ports.output.ai.OrderNoteInterpreter
import org.slf4j.LoggerFactory
import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.prompt.PromptTemplate
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component

/**
 * Turns free-text order notes into [OrderPreferences] with one LLM call.
 *
 * No retry loop: the same notes and prompt give the same kind of answer, so a failed parse is not fixed
 * by asking again. Network errors are already retried by the OpenAI client (spring.ai.openai.chat.max-retries).
 * On failure this throws, and the caller creates the order without preferences.
 */
@Component
class AIOrderNoteInterpreter(
    @Qualifier("openAIChatClient") private val chatClient: ChatClient,
    @Value("classpath:/prompts/order-note-interpreter/system.st") private val systemPrompt: Resource,
    @Value("classpath:/prompts/order-note-interpreter/user.st") userPrompt: Resource,
) : OrderNoteInterpreter {

    private val userPromptTemplate = PromptTemplate(userPrompt)

    override fun interpret(orderNotes: String): OrderPreferences? =
        try {
            chatClient
                .prompt(userPromptTemplate.create(mapOf("orderNotes" to orderNotes)))
                .system(systemPrompt)
                .call()
                .entity(OrderPreferences::class.java)
        } catch (e: RuntimeException) {
            logger.warn("Failed to interpret order notes: {}", e.message)
            throw AIOrderNoteInterpreterException("Failed to interpret order notes", e)
        }

    private companion object {
        val logger = LoggerFactory.getLogger(AIOrderNoteInterpreter::class.java)
    }
}
