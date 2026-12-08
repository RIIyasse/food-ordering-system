package com.ilyasse.foodordering.common.test

import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.Network
import org.testcontainers.containers.wait.strategy.Wait
import org.testcontainers.kafka.ConfluentKafkaContainer
import org.testcontainers.lifecycle.Startable
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import org.yaml.snakeyaml.Yaml
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration

/**
 * What sends the `outbox_event` rows of a service to Kafka (ADR-0004), in Docker: PostgreSQL with logical decoding and the
 * `debezium` user, Kafka, the Schema Registry, and Kafka Connect with Debezium. Use it as a static `@Container`.
 *
 * The connector is the one the cluster runs: its configuration is read from deploy/local/kafka/connector-outbox.yaml (the
 * `outbox.connector-file` system property), and only the database's address and credentials change. Same versions as the
 * cluster for Debezium and the Schema Registry.
 */
class OutboxCdcPlatform(private val schema: String) : Startable {

    private val network: Network = Network.newNetwork()

    val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
        .withNetwork(network)
        .withNetworkAliases(POSTGRES)
        .withCommand("postgres", "-c", "fsync=off", "-c", "wal_level=logical")
        .withUrlParam("currentSchema", schema)
        .withUrlParam("stringtype", "unspecified")

    private val kafka: ConfluentKafkaContainer = ConfluentKafkaContainer("confluentinc/cp-kafka:8.4.1")
        .withNetwork(network)
        .withListener("kafka:19092")

    private val schemaRegistry: GenericContainer<*> =
        GenericContainer(DockerImageName.parse("confluentinc/cp-schema-registry:8.4.1"))
            .withNetwork(network)
            .withEnv("SCHEMA_REGISTRY_HOST_NAME", "schema-registry")
            .withEnv("SCHEMA_REGISTRY_LISTENERS", "http://0.0.0.0:8081")
            .withEnv("SCHEMA_REGISTRY_KAFKASTORE_BOOTSTRAP_SERVERS", "PLAINTEXT://kafka:19092")
            .withExposedPorts(8081)
            .waitingFor(Wait.forHttp("/subjects").withStartupTimeout(STARTUP_TIMEOUT))

    private val connect: GenericContainer<*> =
        GenericContainer(DockerImageName.parse("quay.io/debezium/connect:3.7.1.Final"))
            .withNetwork(network)
            .withEnv("BOOTSTRAP_SERVERS", "kafka:19092")
            .withEnv("GROUP_ID", "connect")
            .withEnv("CONFIG_STORAGE_TOPIC", "connect-configs")
            .withEnv("OFFSET_STORAGE_TOPIC", "connect-offsets")
            .withEnv("STATUS_STORAGE_TOPIC", "connect-status")
            .withExposedPorts(8083)
            .waitingFor(Wait.forHttp("/connectors").withStartupTimeout(STARTUP_TIMEOUT))

    private var connectorStarted = false

    val bootstrapServers: String get() = kafka.bootstrapServers
    val schemaRegistryUrl: String get() = "http://${schemaRegistry.host}:${schemaRegistry.getMappedPort(8081)}"

    override fun start() {
        postgres.start()
        // Before the service's Flyway, which grants debezium the SELECT on outbox_event only if the user exists.
        execute("CREATE ROLE debezium LOGIN REPLICATION PASSWORD 'debezium'")
        kafka.start()
        schemaRegistry.start()
        connect.start()
    }

    override fun stop() {
        listOf(connect, schemaRegistry, kafka, postgres).forEach { it.stop() }
        network.close()
    }

    /**
     * Creates the publication, as deploy/local/postgresql/publication.yaml does, then the connector, and waits until it
     * reads the WAL. Call it once the service's Flyway has created `outbox_event`; the next calls do nothing.
     */
    fun startConnector() {
        if (connectorStarted) return
        execute("""CREATE PUBLICATION outbox_publication FOR TABLE "$schema".outbox_event WITH (publish = 'insert')""")
        val config = connectorConfig() + mapOf(
            "database.hostname" to POSTGRES,
            "database.user" to "debezium",
            "database.password" to "debezium",
            "database.dbname" to postgres.databaseName,
            "table.include.list" to "$schema.outbox_event",
        )
        val request = HttpRequest.newBuilder(URI.create("http://${connect.host}:${connect.getMappedPort(8083)}/connectors/outbox-connector/config"))
            .header("Content-Type", "application/json")
            .PUT(HttpRequest.BodyPublishers.ofString(JsonMapper().writeValueAsString(config)))
            .build()
        val response = HttpClient.newHttpClient().use { it.send(request, HttpResponse.BodyHandlers.ofString()) }
        check(response.statusCode() in 200..299) { "Connector refused: ${response.statusCode()} ${response.body()}" }
        awaitConnectorReading()
        connectorStarted = true
    }

    /** Kills Kafka Connect (SIGKILL: it saves nothing), as a lost node would. */
    fun killConnect() {
        connect.dockerClient.killContainerCmd(connect.containerId).exec()
    }

    /** Starts Kafka Connect again after [killConnect]: it finds its connector and its position in Kafka. */
    fun restartConnect() {
        connect.dockerClient.startContainerCmd(connect.containerId).exec()
        awaitConnectorReading()
    }

    /** Waits until Debezium holds its replication slot. */
    private fun awaitConnectorReading() {
        val deadline = System.nanoTime() + STARTUP_TIMEOUT.toNanos()
        while (!slotIsActive()) {
            check(System.nanoTime() < deadline) { "Debezium does not read the WAL:\n${connect.logs.takeLast(5000)}" }
            Thread.sleep(200)
        }
    }

    private fun slotIsActive(): Boolean = postgres.createConnection("").use { connection ->
        connection.createStatement().use { statement ->
            statement.executeQuery("SELECT 1 FROM pg_replication_slots WHERE slot_name = 'outbox_slot' AND active").next()
        }
    }

    private fun execute(sql: String) {
        postgres.createConnection("").use { connection -> connection.createStatement().use { it.execute(sql) } }
    }

    private fun connectorConfig(): Map<String, String> {
        val file = Path.of(checkNotNull(System.getProperty("outbox.connector-file")) { "outbox.connector-file is not set" })
        val spec = Files.newBufferedReader(file).use { Yaml().load<Map<String, Any>>(it) }["spec"] as Map<*, *>
        val config = (spec["config"] as Map<*, *>).entries.associate { (key, value) -> key.toString() to value.toString() }
        return config + mapOf("connector.class" to spec["class"].toString(), "tasks.max" to spec["tasksMax"].toString())
    }

    private companion object {
        const val POSTGRES = "postgres"
        val STARTUP_TIMEOUT: Duration = Duration.ofMinutes(2)
    }
}
