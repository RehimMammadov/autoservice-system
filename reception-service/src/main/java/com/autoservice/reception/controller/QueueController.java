package com.autoservice.reception.controller;

import com.autoservice.reception.dto.response.QueueResponse;
import com.autoservice.reception.service.QueueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Queue", description = "Cars waiting for a free bay")
@RestController
@RequestMapping("/api/reception/queue")
@RequiredArgsConstructor
public class QueueController {

    private final QueueService queueService;

    @Operation(summary = "Waiting queue in arrival order with waiting time and free bays count")
    @GetMapping
    public QueueResponse getQueue() {
        return queueService.getQueue();
    }
}
