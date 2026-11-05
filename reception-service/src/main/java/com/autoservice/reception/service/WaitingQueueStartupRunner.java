package com.autoservice.reception.service;

import com.autoservice.common.messaging.MessageHeaders;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class WaitingQueueStartupRunner {

    private final BayAssignmentService bayAssignmentService;

    @EventListener(ApplicationReadyEvent.class)
    public void assignWaitingCars() {
        MDC.put(MessageHeaders.MDC_CORRELATION_ID, "startup-" + UUID.randomUUID());
        try {
            int assigned = bayAssignmentService.assignWaitingVisits();
            log.info("Startup queue check: {} waiting car(s) assigned to bays", assigned);
        } finally {
            MDC.remove(MessageHeaders.MDC_CORRELATION_ID);
        }
    }
}
