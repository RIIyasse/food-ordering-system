package com.ilyasse.foodordering.customer.application.outbox

import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerOutboxRepository
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.Instant
import java.util.UUID
import kotlin.time.Clock

class CustomerOutboxRelayTest {
    private val customerOutboxRepository: CustomerOutboxRepository = mock()
    private val publisher: CustomerEventPublisher = mock()
    private val relay = CustomerOutboxRelay(CustomerOutbox(customerOutboxRepository), publisher)

    @Test
    fun `publishes the STARTED messages oldest first and records what the message bus answered`() {
        val first = message()
        val second = message()
        whenever(customerOutboxRepository.findByOutboxStatus(OutboxStatus.STARTED)).thenReturn(listOf(first, second))
        whenever(customerOutboxRepository.save(any())).thenAnswer { it.arguments[0] }
        // The bus accepts the first event and refuses the second.
        doAnswer {
            val message = it.arguments[0] as CustomerOutboxMessage
            @Suppress("UNCHECKED_CAST")
            val callback = it.arguments[1] as (CustomerOutboxMessage, OutboxStatus) -> Unit
            callback(message, if (message == first) OutboxStatus.COMPLETED else OutboxStatus.FAILED)
        }.whenever(publisher).publish(any(), any())

        relay.processOutboxMessage()

        val published = argumentCaptor<CustomerOutboxMessage>().apply { verify(publisher, times(2)).publish(capture(), any()) }
        assertThat(published.allValues).containsExactly(first, second)
        val saved = argumentCaptor<CustomerOutboxMessage>().apply { verify(customerOutboxRepository, times(2)).save(capture()) }
        assertThat(saved.allValues.map { it.id to it.outboxStatus })
            .containsExactly(first.id to OutboxStatus.COMPLETED, second.id to OutboxStatus.FAILED)
        assertThat(saved.allValues).allSatisfy { assertThat(it.processedAt).isNotNull() }
    }

    @Test
    fun `does nothing when no message is waiting`() {
        whenever(customerOutboxRepository.findByOutboxStatus(OutboxStatus.STARTED)).thenReturn(emptyList())

        relay.processOutboxMessage()

        verify(publisher, never()).publish(any(), any())
    }

    private fun message() = CustomerOutboxMessage(
        id = UUID.randomUUID(),
        createdAt = Clock.System.now(),
        processedAt = null,
        payload = CustomerEventPayload(
            customerId = UUID.randomUUID(),
            username = "user",
            firstName = "First",
            lastName = "Last",
            eventType = CustomerEventType.CREATED,
            createdAt = Instant.now(),
        ),
        outboxStatus = OutboxStatus.STARTED,
    )
}
