package com.ilyasse.foodordering.common.test

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.springframework.context.ConfigurableApplicationContext
import org.testcontainers.DockerClientFactory
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

/**
 * Kubernetes can see the service's health (ADR-0003, rule 2): the running application answers the liveness and
 * readiness probes and /actuator/info over HTTP, and keeps every other Actuator endpoint off the web.
 *
 * Abstract: JUnit runs its test once per subclass, one subclass per service in its bootstrap module.
 */
abstract class HealthEndpointsIT(
    /** The service's @SpringBootApplication class. */
    private val application: Class<*>,
    /** The service's schema, as in its datasource URL (`currentSchema`). */
    private val schema: String,
    /** The Flyway locations to run with. */
    private val flywayLocations: String = "classpath:db/migration",
    /** Service-specific arguments that keep the application away from Kafka and other outside services. */
    private val extraArguments: List<String> = emptyList(),
) {

    private val http = HttpClient.newHttpClient()

    @Test
    fun `the probes and info answer over HTTP, the other endpoints do not`() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable, "Docker is not running")

        serviceDatabase(schema).use { database ->
            database.start()

            runServiceApplication(application, database, flywayLocations, extraArguments).use { context ->
                val liveness = get(context, "/actuator/health/liveness")
                assertThat(liveness.statusCode()).isEqualTo(200)
                assertThat(liveness.body()).contains("\"UP\"")

                // Started, so ready: the readiness state turns to ACCEPTING_TRAFFIC once the application has started.
                val readiness = get(context, "/actuator/health/readiness")
                assertThat(readiness.statusCode()).isEqualTo(200)
                assertThat(readiness.body()).contains("\"UP\"")

                assertThat(get(context, "/actuator/info").statusCode()).isEqualTo(200)

                // Not exposed: they would show the configuration (passwords included) and the beans.
                assertThat(get(context, "/actuator/env").statusCode()).isEqualTo(404)
                assertThat(get(context, "/actuator/beans").statusCode()).isEqualTo(404)
            }
        }
    }

    private fun get(context: ConfigurableApplicationContext, path: String): HttpResponse<String> {
        val port = context.environment.getRequiredProperty("local.server.port")
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port$path")).GET().build()
        return http.send(request, HttpResponse.BodyHandlers.ofString())
    }
}
