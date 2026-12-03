package com.ilyasse.foodordering.outbox.config

import com.ilyasse.foodordering.outbox.OutboxRelayProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling

/**
 * Turns on @Scheduled, and binds the relays' `outbox-relay.*` settings, in every service that has this module and
 * scans com.ilyasse.foodordering.
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(OutboxRelayProperties::class)
class SchedulerConfig
