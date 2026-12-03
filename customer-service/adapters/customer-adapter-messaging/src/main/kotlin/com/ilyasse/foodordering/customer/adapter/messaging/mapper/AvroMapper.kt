package com.ilyasse.foodordering.customer.adapter.messaging.mapper

import com.ilyasse.foodordering.customer.application.outbox.CustomerEventPayload
import com.ilyasse.foodordering.kafka.order.avro.model.CustomerAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.CustomerEventType

// The one boundary between the customer events and their Avro wire format.

fun CustomerEventPayload.toAvro(): CustomerAvroModel =
    CustomerAvroModel.newBuilder()
        .setId(customerId)
        .setUsername(username)
        .setFirstName(firstName)
        .setLastName(lastName)
        .setCustomerEventType(CustomerEventType.valueOf(eventType.name))
        .setCreatedAt(createdAt)
        .setVersion(version)
        .build()
