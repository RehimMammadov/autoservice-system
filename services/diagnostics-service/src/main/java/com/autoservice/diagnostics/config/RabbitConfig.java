package com.autoservice.diagnostics.config;

import com.autoservice.common.messaging.RabbitQueues;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    @Bean
    public DirectExchange autoserviceExchange() {
        return ExchangeBuilder.directExchange(RabbitQueues.EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(RabbitQueues.DLX).durable(true).build();
    }

    @Bean
    public Queue partsReserveQueue() {
        return QueueBuilder.durable(RabbitQueues.PARTS_RESERVE)
                .deadLetterExchange(RabbitQueues.DLX)
                .deadLetterRoutingKey(RabbitQueues.dlq(RabbitQueues.PARTS_RESERVE))
                .build();
    }

    @Bean
    public Queue partsReserveDeadLetterQueue() {
        return QueueBuilder.durable(RabbitQueues.dlq(RabbitQueues.PARTS_RESERVE)).build();
    }

    @Bean
    public Binding partsReserveBinding(Queue partsReserveQueue, DirectExchange autoserviceExchange) {
        return BindingBuilder.bind(partsReserveQueue).to(autoserviceExchange).with(RabbitQueues.PARTS_RESERVE);
    }

    @Bean
    public Binding partsReserveDeadLetterBinding(Queue partsReserveDeadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(partsReserveDeadLetterQueue).to(deadLetterExchange)
                .with(RabbitQueues.dlq(RabbitQueues.PARTS_RESERVE));
    }

    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
