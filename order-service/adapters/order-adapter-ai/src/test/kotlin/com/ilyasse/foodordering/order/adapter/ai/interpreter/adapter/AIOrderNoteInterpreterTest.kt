package com.ilyasse.foodordering.order.adapter.ai.interpreter.adapter

import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.common.domain.valueobject.SpiceLevel
import com.ilyasse.foodordering.order.adapter.ai.exception.AIOrderNoteInterpreterException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.junit.jupiter.api.Test
import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.messages.AssistantMessage
import org.springframework.ai.chat.model.ChatModel
import org.springframework.ai.chat.model.ChatResponse
import org.springframework.ai.chat.model.Generation
import org.springframework.ai.chat.prompt.Prompt
import org.springframework.core.io.ClassPathResource

/**
 * Uses a real ChatClient on top of a fake ChatModel: the real prompt files are loaded and rendered,
 * and only the LLM itself is replaced.
 */
class AIOrderNoteInterpreterTest {

    private val chatModel = FakeChatModel()
    private val interpreter = AIOrderNoteInterpreter(
        chatClient = ChatClient.builder(chatModel).build(),
        systemPrompt = ClassPathResource("prompts/order-note-interpreter/system.st"),
        userPrompt = ClassPathResource("prompts/order-note-interpreter/user.st"),
    )

    @Test
    fun `parses the LLM response into order preferences`() {
        chatModel.answer(
            """
            {"removeIngredients":["onions"],"addIngredients":["cheese"],"spiceLevel":"HIGH",
             "specialInstructions":"well cooked","deliveryInstructions":"leave at the door"}
            """
        )

        val preferences = interpreter.interpret("no onions, extra cheese, very spicy, well cooked, leave at the door")

        assertThat(preferences).isEqualTo(
            OrderPreferences(
                removeIngredients = listOf("onions"),
                addIngredients = listOf("cheese"),
                spiceLevel = SpiceLevel.HIGH,
                specialInstructions = "well cooked",
                deliveryInstructions = "leave at the door",
            )
        )
    }

    @Test
    fun `sends the instructions as system prompt and the notes inside delimiters`() {
        chatModel.answer("{}")

        interpreter.interpret("no onions")

        val prompt = chatModel.lastPrompt!!
        assertThat(prompt.systemMessage.text).contains("extracts structured food order preferences")
        assertThat(prompt.userMessage.text)
            .contains("<order_notes>\nno onions\n</order_notes>")
            .contains("removeIngredients") // the JSON schema from the output converter
    }

    @Test
    fun `uses the defaults for fields the LLM leaves out or sets to null`() {
        chatModel.answer("""{"removeIngredients":["onions"],"spiceLevel":null}""")

        val preferences = interpreter.interpret("no onions")

        assertThat(preferences).isEqualTo(OrderPreferences(removeIngredients = listOf("onions")))
    }

    @Test
    fun `ignores think blocks and markdown fences around the JSON`() {
        chatModel.answer("<think>The customer wants it mild.</think>\n```json\n{\"spiceLevel\":\"LITTLE\"}\n```")

        val preferences = interpreter.interpret("not too spicy please")

        assertThat(preferences).isEqualTo(OrderPreferences(spiceLevel = SpiceLevel.LITTLE))
    }

    @Test
    fun `throws when the LLM response is empty`() {
        chatModel.answer("")

        assertThatExceptionOfType(AIOrderNoteInterpreterException::class.java)
            .isThrownBy { interpreter.interpret("no onions") }
    }

    @Test
    fun `throws when the LLM response is not valid order preferences`() {
        chatModel.answer("Sure! The customer does not want onions.")

        assertThatExceptionOfType(AIOrderNoteInterpreterException::class.java)
            .isThrownBy { interpreter.interpret("no onions") }
            .withMessageContaining("Failed to interpret order notes")
    }

    @Test
    fun `throws when the LLM call fails`() {
        chatModel.failWith(IllegalStateException("provider unavailable"))

        assertThatExceptionOfType(AIOrderNoteInterpreterException::class.java)
            .isThrownBy { interpreter.interpret("no onions") }
            .withMessageContaining("Failed to interpret order notes")
            .withRootCauseInstanceOf(IllegalStateException::class.java)
    }

    /** Answers every call with the configured text (or failure) and remembers the last prompt it received. */
    private class FakeChatModel : ChatModel {
        var lastPrompt: Prompt? = null
        private var response: () -> ChatResponse = { error("no answer configured") }

        fun answer(text: String) {
            response = { ChatResponse(listOf(Generation(AssistantMessage(text.trimIndent())))) }
        }

        fun failWith(error: RuntimeException) {
            response = { throw error }
        }

        override fun call(prompt: Prompt): ChatResponse {
            lastPrompt = prompt
            return response()
        }
    }
}
