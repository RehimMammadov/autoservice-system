package com.autoservice.billing.service;

import com.autoservice.billing.config.RabbitConfig;
import com.autoservice.billing.dto.response.DeadLetterResponse;
import com.autoservice.billing.exception.NotFoundException;
import com.autoservice.billing.messaging.DeadLetterRecoverer;
import com.autoservice.common.messaging.RabbitQueues;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeadLetterService {

    private final RabbitTemplate rabbitTemplate;
    private final AmqpAdmin amqpAdmin;

    public List<DeadLetterResponse> overview() {
        return RabbitConfig.BILLING_QUEUES.stream()
                .map(queue -> new DeadLetterResponse(queue, RabbitQueues.dlq(queue), count(RabbitQueues.dlq(queue)),
                        List.of()))
                .toList();
    }

    public DeadLetterResponse replay(String queue, int limit) {
        if (!RabbitConfig.BILLING_QUEUES.contains(queue)) {
            throw new NotFoundException("Billing queue " + queue + " not found, expected one of "
                    + RabbitConfig.BILLING_QUEUES);
        }
        String deadLetterQueue = RabbitQueues.dlq(queue);
        List<DeadLetterResponse.Failure> replayed = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            Message message = rabbitTemplate.receive(deadLetterQueue);
            if (message == null) {
                break;
            }
            MessageProperties properties = message.getMessageProperties();
            replayed.add(new DeadLetterResponse.Failure(properties.getMessageId(),
                    header(properties, DeadLetterRecoverer.EXCEPTION_TYPE),
                    header(properties, DeadLetterRecoverer.EXCEPTION_MESSAGE),
                    header(properties, DeadLetterRecoverer.FAILED_AT)));
            List.of(DeadLetterRecoverer.ORIGINAL_QUEUE, DeadLetterRecoverer.EXCEPTION_TYPE,
                    DeadLetterRecoverer.EXCEPTION_MESSAGE, DeadLetterRecoverer.FAILED_AT,
                    DeadLetterRecoverer.ATTEMPTS).forEach(properties.getHeaders()::remove);
            rabbitTemplate.send(RabbitQueues.EXCHANGE, queue, message);
        }
        log.info("Replayed {} message(s) from {} back to {}", replayed.size(), deadLetterQueue, queue);
        return new DeadLetterResponse(queue, deadLetterQueue, count(deadLetterQueue), replayed);
    }

    private long count(String queue) {
        return Optional.ofNullable(amqpAdmin.getQueueInfo(queue))
                .map(QueueInformation::getMessageCount)
                .orElse(0);
    }

    private String header(MessageProperties properties, String name) {
        Object value = properties.getHeaders().get(name);
        return value == null ? null : value.toString();
    }
}
