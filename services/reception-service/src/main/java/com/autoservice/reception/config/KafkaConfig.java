package com.autoservice.reception.config;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.messaging.KafkaTopics;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

@Slf4j
@Configuration
public class KafkaConfig {

    @Bean
    public NewTopic carEventsTopic() {
        return TopicBuilder.name(KafkaTopics.CAR_EVENTS)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic billingEventsTopic() {
        return TopicBuilder.name(KafkaTopics.BILLING_EVENTS)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public ProducerFactory<String, DomainEvent> domainEventProducerFactory(KafkaProperties properties,
                                                                         SslBundles sslBundles,
                                                                         ObjectMapper objectMapper) {
        return new DefaultKafkaProducerFactory<>(
                properties.buildProducerProperties(sslBundles),
                new StringSerializer(),
                new JsonSerializer<>(objectMapper));
    }

    @Bean
    public KafkaTemplate<String, DomainEvent> domainEventKafkaTemplate(
            ProducerFactory<String, DomainEvent> domainEventProducerFactory) {
        return new KafkaTemplate<>(domainEventProducerFactory);
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler() {
        return new DefaultErrorHandler(
                (consumerRecord, exception) -> log.error("Skipping {}-{} offset {} after retries: {}",
                        consumerRecord.topic(), consumerRecord.partition(), consumerRecord.offset(),
                        exception.getMessage()),
                new FixedBackOff(1000L, 3L));
    }
}
