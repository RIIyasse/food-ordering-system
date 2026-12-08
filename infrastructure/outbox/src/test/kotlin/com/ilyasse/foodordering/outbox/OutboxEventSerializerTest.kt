package com.ilyasse.foodordering.outbox

import com.ilyasse.foodordering.kafka.config.data.KafkaConfigData
import com.sun.net.httpserver.HttpServer
import org.apache.avro.Schema
import org.apache.avro.SchemaBuilder
import org.apache.avro.specific.SpecificRecord
import org.apache.kafka.common.errors.SerializationException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test

class OutboxEventSerializerTest {

    private val requests = CopyOnWriteArrayList<String>()

    /** A Schema Registry that gives every schema the id 42. */
    private val registry = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") { exchange ->
            requests += "${exchange.requestMethod} ${exchange.requestURI.path}"
            exchange.requestBody.readAllBytes()
            val answer = """{"subject":"greeting-value","version":1,"id":42}""".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/vnd.schemaregistry.v1+json")
            exchange.sendResponseHeaders(200, answer.size.toLong())
            exchange.responseBody.use { it.write(answer) }
        }
        start()
    }

    private val serializer = OutboxEventSerializer(
        KafkaConfigData(
            bootstrapServers = "not-used",
            schemaRegistryUrlKey = "schema.registry.url",
            schemaRegistryUrl = "http://${registry.address.hostString}:${registry.address.port}",
            numOfPartitions = 1,
            replicationFactor = 1,
        ),
        listOf(OutboxEventSchema("greeting", Greeting.SCHEMA)),
    )

    @AfterTest
    fun stop() {
        serializer.destroy()
        registry.stop(0)
    }

    @Test
    fun `once started, an event is serialized without the Schema Registry`() {
        serializer.afterPropertiesSet()
        assertThat(requests).contains("POST /subjects/greeting-value/versions") // registered
        registry.stop(0)
        requests.clear()

        val value = ByteBuffer.wrap(serializer.serialize("greeting", Greeting("hello")))

        // The Confluent format: a zero byte, the schema id, then the Avro record (a string: its length, its bytes).
        assertThat(value.get()).isZero()
        assertThat(value.getInt()).isEqualTo(42)
        assertThat(ByteArray(value.remaining()).also(value::get)).isEqualTo(byteArrayOf(10) + "hello".toByteArray())
        assertThat(requests).isEmpty()
    }

    @Test
    fun `the service does not start without the Schema Registry`() {
        registry.stop(0)

        assertThatThrownBy { serializer.afterPropertiesSet() }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("greeting-value")
    }

    @Test
    fun `writing an event never registers its schema`() {
        // Not started, so not registered: the serializer only looks the schema up.
        runCatching { serializer.serialize("other", Greeting("hello")) }
            .onFailure { assertThat(it).isInstanceOf(SerializationException::class.java) }

        assertThat(requests).isNotEmpty().doesNotContain("POST /subjects/other-value/versions")
    }

    /** Stands in for a class generated from an .avsc file. */
    class Greeting(private var text: String) : SpecificRecord {
        override fun getSchema(): Schema = SCHEMA
        override fun get(field: Int): Any = text
        override fun put(field: Int, value: Any) { text = value.toString() }

        companion object {
            val SCHEMA: Schema = SchemaBuilder.record("Greeting").namespace("test").fields().requiredString("text").endRecord()
        }
    }
}
