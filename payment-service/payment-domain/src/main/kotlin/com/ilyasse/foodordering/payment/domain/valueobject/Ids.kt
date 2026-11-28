package com.ilyasse.foodordering.payment.domain.valueobject

import com.ilyasse.foodordering.common.domain.ddd.Identifier
import java.util.UUID

@JvmInline value class PaymentId(override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = PaymentId(UUID.randomUUID()) }
}

@JvmInline value class CreditEntryId(override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = CreditEntryId(UUID.randomUUID()) }
}

@JvmInline value class CreditHistoryId(override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = CreditHistoryId(UUID.randomUUID()) }
}
