package com.ilyasse.foodordering.outbox.config

import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling

/** Turns on @Scheduled in every service that has this module and scans com.ilyasse.foodordering. */
@Configuration
@EnableScheduling
class SchedulerConfig
