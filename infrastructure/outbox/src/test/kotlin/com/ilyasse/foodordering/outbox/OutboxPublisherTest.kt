package com.ilyasse.foodordering.outbox

import org.assertj.core.api.Assertions.assertThat
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import kotlin.test.Test

class OutboxPublisherTest {

    @Configuration
    class Beans {
        @Bean
        @ConditionalOnOutboxRelay
        fun relay() = "relay"

        @Bean
        @ConditionalOnOutboxCdc
        fun cdc() = "cdc"
    }

    private val contextRunner = ApplicationContextRunner().withUserConfiguration(Beans::class.java)

    @Test
    fun `the relay is the default`() = assertBeans(null, "relay")

    @Test
    fun `relay creates the relay only`() = assertBeans("relay", "relay")

    @Test
    fun `cdc creates no relay`() = assertBeans("cdc", "cdc")

    @Test
    fun `cdc-drain keeps the relay beside cdc`() = assertBeans("cdc-drain", "relay", "cdc")

    @Test
    fun `an unknown publisher stops the service instead of leaving the events without a sender`() {
        contextRunner.withPropertyValues("outbox.publisher=debezium").run { context -> assertThat(context).hasFailed() }
    }

    private fun assertBeans(publisher: String?, vararg expected: String) {
        val runner = if (publisher == null) contextRunner else contextRunner.withPropertyValues("outbox.publisher=$publisher")
        runner.run { context ->
            assertThat(context.getBeansOfType(String::class.java).values).containsExactlyInAnyOrder(*expected)
        }
    }
}
