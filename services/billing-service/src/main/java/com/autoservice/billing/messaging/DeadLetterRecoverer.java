package com.autoservice.billing.messaging;

import com.autoservice.common.messaging.RabbitQueues;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;

import java.time.Instant;

@Slf4j
@RequiredArgsConstructor
public class DeadLetterRecoverer implements MessageRecoverer {

    public static final String ORIGINAL_QUEUE = "x-original-queue";
    public static final String EXCEPTION_MESSAGE = "x-exception-message";
    public static final String EXCEPTION_TYPE = "x-exception-type";
    public static final String FAILED_AT = "x-failed-at";
    public static final String ATTEMPTS = "x-attempts";

    private final RabbitTemplate rabbitTemplate;
    private final int attempts;

    @Override
    public void recover(Message message, Throwable cause) {
        MessageProperties properties = message.getMessageProperties();
        String queue = properties.getConsumerQueue();
        Throwable root = rootCause(cause);
        properties.setHeader(ORIGINAL_QUEUE, queue);
        properties.setHeader(EXCEPTION_TYPE, root.getClass().getSimpleName());
        properties.setHeader(EXCEPTION_MESSAGE, truncate(root.getMessage()));
        properties.setHeader(FAILED_AT, Instant.now().toString());
        properties.setHeader(ATTEMPTS, attempts);
        String deadLetterQueue = RabbitQueues.dlq(queue);
        rabbitTemplate.send(RabbitQueues.DLX, deadLetterQueue, message);
        log.error("Message {} from {} failed {} time(s), moved to {}: {}: {}", properties.getMessageId(), queue,
                attempts, deadLetterQueue, root.getClass().getSimpleName(), root.getMessage());
    }

    private Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    private String truncate(String value) {
        if (value == null) {
            return "no message";
        }
        return value.length() > 500 ? value.substring(0, 500) : value;
    }
}
