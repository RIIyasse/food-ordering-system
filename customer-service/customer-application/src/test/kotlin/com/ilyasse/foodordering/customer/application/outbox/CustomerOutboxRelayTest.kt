package com.ilyasse.foodordering.customer.application.outbox

import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerOutboxRepository
import com.ilyasse.foodordering.outbox.OutboxRelayProperties
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CompletableFuture
import kotlin.time.Clock

class CustomerOutboxRelayTest {
    private val customerOutboxRepository: CustomerOutboxRepository = mock()
    private val publisher: CustomerEventPublisher = mock()
    private val relay = CustomerOutboxRelay(
        CustomerOutbox(customerOutboxRepository),
        publisher,
        OutboxRelayProperties(batchSize = 50, sendTimeout = Duration.ofMillis(200), maxAttempts = 3),
    )

    @Test
    fun `sends the claimed messages oldest first and records what the message bus answered`() {
        val sent = message()
        val refused = message()
        whenever(customerOutboxRepository.claim(OutboxStatus.STARTED, 50)).thenReturn(listOf(sent, refused))
        whenever(customerOutboxRepository.save(any())).thenAnswer { it.arguments[0] }
        // The bus accepts the first event and refuses the second.
        whenever(publisher.publish(any())).thenAnswer {
            CompletableFuture.completedFuture(if (it.arguments[0] == sent) OutboxStatus.COMPLETED else OutboxStatus.FAILED)
        }

        relay.processOutboxMessage()

        val published = argumentCaptor<CustomerOutboxMessage>().apply { verify(publisher, times(2)).publish(capture()) }
        assertThat(published.allValues).containsExactly(sent, refused)
        // The refused event stays STARTED, with one attempt, for the next run.
        assertThat(saved(times = 2).map { Triple(it.id, it.outboxStatus, it.attempts) }).containsExactly(
            Triple(sent.id, OutboxStatus.COMPLETED, 1),
            Triple(refused.id, OutboxStatus.STARTED, 1),
        )
    }

    @Test
    fun `a message not acknowledged within the send timeout is sent again on the next run`() {
        val message = message()
        whenever(customerOutboxRepository.claim(OutboxStatus.STARTED, 50)).thenReturn(listOf(message))
        whenever(customerOutboxRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(publisher.publish(any())).thenReturn(CompletableFuture()) // never acknowledged

        relay.processOutboxMessage()

        assertThat(saved().single().let { it.outboxStatus to it.attempts }).isEqualTo(OutboxStatus.STARTED to 1)
    }

    @Test
    fun `a message refused on its last allowed attempt is FAILED`() {
        val message = message().copy(attempts = 2)
        whenever(customerOutboxRepository.claim(OutboxStatus.STARTED, 50)).thenReturn(listOf(message))
        whenever(customerOutboxRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(publisher.publish(any())).thenReturn(CompletableFuture.completedFuture(OutboxStatus.FAILED))

        relay.processOutboxMessage()

        assertThat(saved().single().let { it.outboxStatus to it.attempts }).isEqualTo(OutboxStatus.FAILED to 3)
    }

    @Test
    fun `does nothing when no message is waiting`() {
        whenever(customerOutboxRepository.claim(OutboxStatus.STARTED, 50)).thenReturn(emptyList())

        relay.processOutboxMessage()

        verify(publisher, never()).publish(any())
    }

    private fun saved(times: Int = 1): List<CustomerOutboxMessage> =
        argumentCaptor<CustomerOutboxMessage>().apply { verify(customerOutboxRepository, times(times)).save(capture()) }
            .allValues
            .onEach { assertThat(it.processedAt).isNotNull() }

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
