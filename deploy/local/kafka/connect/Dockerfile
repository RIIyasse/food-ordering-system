# check=skip=InvalidDefaultArgInFrom
# Kafka Connect with the Debezium PostgreSQL connector (ADR-0004): Strimzi's Kafka image plus the plugin.
# Built and loaded into kind by deploy/local/up.sh: Strimzi can build it itself, but only with a registry to push to.
# STRIMZI_VERSION comes from up.sh, so the image always matches the operator. To change a version, also change the tag in
# ../connect.yaml.
ARG STRIMZI_VERSION
# The operator's default Kafka version, which the broker runs (kafka.yaml sets none).
ARG KAFKA_VERSION=4.3.2
FROM quay.io/strimzi/kafka:${STRIMZI_VERSION}-kafka-${KAFKA_VERSION}

ARG DEBEZIUM_VERSION=3.7.1.Final
ARG DEBEZIUM_SHA512=d118c8eb994153c9cb687ee9071d09d07b5a03aafc03f5d898bd8ffa86ba801342be30723736f8d2803ae4a708a33295335f54d9f1af99d8c348461579a85868

USER root:root
RUN set -e; \
    mkdir -p /opt/kafka/plugins; \
    curl -fsSL -o /tmp/debezium.tar.gz "https://repo1.maven.org/maven2/io/debezium/debezium-connector-postgres/${DEBEZIUM_VERSION}/debezium-connector-postgres-${DEBEZIUM_VERSION}-plugin.tar.gz"; \
    echo "${DEBEZIUM_SHA512}  /tmp/debezium.tar.gz" | sha512sum -c -; \
    tar -xzf /tmp/debezium.tar.gz -C /opt/kafka/plugins; \
    rm /tmp/debezium.tar.gz
USER 1001
