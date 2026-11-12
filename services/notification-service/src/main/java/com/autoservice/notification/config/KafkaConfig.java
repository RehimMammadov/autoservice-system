package com.autoservice.notification.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Slf4j
@Configuration
public class KafkaConfig {

    @Bean
    public DefaultErrorHandler kafkaErrorHandler() {
        return new DefaultErrorHandler(
                (consumerRecord, exception) -> log.error("Skipping {}-{} offset {} after retries: {}",
                        consumerRecord.topic(), consumerRecord.partition(), consumerRecord.offset(),
                        exception.getMessage()),
                new FixedBackOff(1000L, 3L));
    }
}
