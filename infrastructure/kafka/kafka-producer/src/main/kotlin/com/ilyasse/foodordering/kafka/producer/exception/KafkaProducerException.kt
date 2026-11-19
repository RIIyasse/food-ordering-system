package com.ilyasse.foodordering.kafka.producer.exception

class KafkaProducerException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
