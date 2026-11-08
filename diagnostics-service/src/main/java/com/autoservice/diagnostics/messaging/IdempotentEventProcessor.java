package com.autoservice.diagnostics.messaging;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.diagnostics.entity.ProcessedMessage;
import com.autoservice.diagnostics.repository.ProcessedMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotentEventProcessor {

    private final ProcessedMessageRepository processedMessageRepository;

    @Transactional
    public void process(DomainEvent event, String topic, Runnable handler) {
        String eventType = event.getClass().getSimpleName();
        if (processedMessageRepository.existsById(event.eventId())) {
            log.info("Duplicate {} {} for visit {} skipped", eventType, event.eventId(), event.visitId());
            return;
        }
        handler.run();
        processedMessageRepository.saveAndFlush(new ProcessedMessage(event.eventId(), eventType, topic));
    }
}
