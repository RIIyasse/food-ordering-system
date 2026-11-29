package com.ilyasse.foodordering.saga

enum class SagaStatus { STARTED, FAILED, SUCCEEDED, PROCESSING, COMPENSATING, COMPENSATED }