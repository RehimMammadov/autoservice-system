package com.autoservice.diagnostics.config;

import com.autoservice.common.messaging.RabbitQueues;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class RabbitConfig {

    private static final List<String> COMMAND_QUEUES =
            List.of(RabbitQueues.PARTS_RESERVE, RabbitQueues.PARTS_RELEASE, RabbitQueues.PARTS_CONSUME,
                    RabbitQueues.PARTS_REQUESTS_CLOSE,
                    RabbitQueues.BILLING_ESTIMATE, RabbitQueues.BILLING_INVOICE);

    @Bean
    public Declarables commandTopology() {
        DirectExchange exchange = ExchangeBuilder.directExchange(RabbitQueues.EXCHANGE).durable(true).build();
        DirectExchange deadLetterExchange = ExchangeBuilder.directExchange(RabbitQueues.DLX).durable(true).build();
        List<Declarable> declarables = new ArrayList<>(List.of(exchange, deadLetterExchange));
        for (String name : COMMAND_QUEUES) {
            String deadLetterName = RabbitQueues.dlq(name);
            Queue queue = QueueBuilder.durable(name)
                    .deadLetterExchange(RabbitQueues.DLX)
                    .deadLetterRoutingKey(deadLetterName)
                    .build();
            Queue deadLetterQueue = QueueBuilder.durable(deadLetterName).build();
            declarables.add(queue);
            declarables.add(deadLetterQueue);
            declarables.add(BindingBuilder.bind(queue).to(exchange).with(name));
            declarables.add(BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(deadLetterName));
        }
        return new Declarables(declarables);
    }

    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
