package com.autoservice.reception.messaging;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.reception.dto.response.LiveBoardResponse;
import com.autoservice.reception.service.LiveBoardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Slf4j
@Component
@RequiredArgsConstructor
public class LiveBoardNotifier {

    private static final Object PENDING_BROADCAST = new Object();

    private final LiveBoardService liveBoardService;
    private final SimpMessagingTemplate messagingTemplate;

    @EventListener
    public void onDomainEvent(DomainEvent event) {
        scheduleBroadcast();
    }

    @EventListener
    public void onBayMapChanged(BayMapChangedEvent event) {
        scheduleBroadcast();
    }

    private void scheduleBroadcast() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            broadcast();
            return;
        }
        if (TransactionSynchronizationManager.hasResource(PENDING_BROADCAST)) {
            return;
        }
        TransactionSynchronizationManager.bindResource(PENDING_BROADCAST, Boolean.TRUE);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                broadcast();
            }

            @Override
            public void afterCompletion(int status) {
                TransactionSynchronizationManager.unbindResourceIfPossible(PENDING_BROADCAST);
            }
        });
    }

    private void broadcast() {
        try {
            LiveBoardResponse board = liveBoardService.snapshot();
            messagingTemplate.convertAndSend(LiveBoardTopics.BAYS_TOPIC, board.bays());
            messagingTemplate.convertAndSend(LiveBoardTopics.CARS_IN_SERVICE_TOPIC, board.counter());
            log.debug("Live board broadcast: {} in service, {} waiting, {} free bays",
                    board.counter().inService(), board.counter().waiting(), board.counter().freeBays());
        } catch (RuntimeException ex) {
            log.error("Live board broadcast failed", ex);
        }
    }
}
