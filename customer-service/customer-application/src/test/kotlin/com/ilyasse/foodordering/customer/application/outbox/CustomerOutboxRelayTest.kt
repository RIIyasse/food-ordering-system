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
        OutboxRelayProperties(batchSize = 50, sendTimeout = Duration.ofMillis(200)),
    )

    @Test
    fun `sends the claimed messages oldest first and records what the message bus answered`() {
        val sent = message()
        val refused = message()
        val notSent = message()
        whenever(customerOutboxRepository.claim(OutboxStatus.STARTED, 50)).thenReturn(listOf(sent, refused, notSent))
        whenever(customerOutboxRepository.save(any())).thenAnswer { it.arguments[0] }
        // The bus accepts the first event and refuses the second; the third could not be sent at all.
        whenever(publisher.publish(any())).thenAnswer {
            CompletableFuture.completedFuture(
                when (it.arguments[0]) {
                    sent -> OutboxStatus.COMPLETED
                    refused -> OutboxStatus.FAILED
                    else -> OutboxStatus.STARTED
                }
            )
        }

        relay.processOutboxMessage()

        val published = argumentCaptor<CustomerOutboxMessage>().apply { verify(publisher, times(3)).publish(capture()) }
        assertThat(published.allValues).containsExactly(sent, refused, notSent)
        // The message that was not sent stays STARTED, untouched, for the next run.
        val saved = argumentCaptor<CustomerOutboxMessage>().apply { verify(customerOutboxRepository, times(2)).save(capture()) }
        assertThat(saved.allValues.map { it.id to it.outboxStatus })
            .containsExactly(sent.id to OutboxStatus.COMPLETED, refused.id to OutboxStatus.FAILED)
        assertThat(saved.allValues).allSatisfy { assertThat(it.processedAt).isNotNull() }
    }

    @Test
    fun `a message not acknowledged within the send timeout is FAILED`() {
        val message = message()
        whenever(customerOutboxRepository.claim(OutboxStatus.STARTED, 50)).thenReturn(listOf(message))
        whenever(customerOutboxRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(publisher.publish(any())).thenReturn(CompletableFuture()) // never acknowledged

        relay.processOutboxMessage()

        val saved = argumentCaptor<CustomerOutboxMessage>().apply { verify(customerOutboxRepository).save(capture()) }
        assertThat(saved.firstValue.outboxStatus).isEqualTo(OutboxStatus.FAILED)
    }

    @Test
    fun `does nothing when no message is waiting`() {
        whenever(customerOutboxRepository.claim(OutboxStatus.STARTED, 50)).thenReturn(emptyList())

        relay.processOutboxMessage()

        verify(publisher, never()).publish(any())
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
