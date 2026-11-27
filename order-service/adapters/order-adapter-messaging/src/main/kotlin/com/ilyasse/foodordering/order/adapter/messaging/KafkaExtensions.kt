package com.ilyasse.foodordering.order.adapter.messaging

import org.springframework.kafka.support.SendResult
import java.util.concurrent.CompletableFuture

fun <K : Any, V : Any> CompletableFuture<SendResult<K, V>>.whenComplete(
    onSuccess: (SendResult<K, V>) -> Unit,
    onFailure: (Throwable) -> Unit
): CompletableFuture<SendResult<K, V>> =
    whenComplete { result, ex -> if (ex == null) onSuccess(result) else onFailure(ex) }