package com.ilyasse.foodordering.kafka.producer

import org.springframework.kafka.support.SendResult
import java.util.concurrent.CompletableFuture

/** Runs [onSuccess] or [onFailure] once Kafka acknowledges, or fails to acknowledge, the record. */
fun <K : Any, V : Any> CompletableFuture<SendResult<K, V>>.whenComplete(
    onSuccess: (SendResult<K, V>) -> Unit,
    onFailure: (Throwable) -> Unit
): CompletableFuture<SendResult<K, V>> =
    whenComplete { result, ex -> if (ex == null) onSuccess(result) else onFailure(ex) }
