package com.autoservice.billing.config;

import com.autoservice.billing.messaging.DeadLetterRecoverer;
import com.autoservice.common.messaging.RabbitQueues;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.aopalliance.aop.Advice;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class RabbitConfig {

    public static final List<String> BILLING_QUEUES =
            List.of(RabbitQueues.BILLING_ESTIMATE, RabbitQueues.BILLING_INVOICE);

    @Bean
    public Declarables billingTopology() {
        DirectExchange exchange = ExchangeBuilder.directExchange(RabbitQueues.EXCHANGE).durable(true).build();
        DirectExchange deadLetterExchange = ExchangeBuilder.directExchange(RabbitQueues.DLX).durable(true).build();
        List<Declarable> declarables = new ArrayList<>(List.of(exchange, deadLetterExchange));
        for (String name : BILLING_QUEUES) {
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

    @Bean
    public Advice billingRetryAdvice(RabbitTemplate rabbitTemplate,
                                     @Value("${app.billing.retry.max-attempts:3}") int maxAttempts,
                                     @Value("${app.billing.retry.initial-interval:1s}") Duration initialInterval,
                                     @Value("${app.billing.retry.multiplier:2.0}") double multiplier,
                                     @Value("${app.billing.retry.max-interval:10s}") Duration maxInterval) {
        return RetryInterceptorBuilder.stateless()
                .maxAttempts(maxAttempts)
                .backOffOptions(initialInterval.toMillis(), multiplier, maxInterval.toMillis())
                .recoverer(new DeadLetterRecoverer(rabbitTemplate, maxAttempts))
                .build();
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory,
            Advice billingRetryAdvice) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setAdviceChain(billingRetryAdvice);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}
