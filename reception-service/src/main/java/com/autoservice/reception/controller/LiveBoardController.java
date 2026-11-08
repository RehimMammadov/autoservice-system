package com.autoservice.reception.controller;

import com.autoservice.reception.dto.response.BayResponse;
import com.autoservice.reception.dto.response.CarsInServiceCounterResponse;
import com.autoservice.reception.dto.response.LiveBoardResponse;
import com.autoservice.reception.messaging.LiveBoardTopics;
import com.autoservice.reception.service.LiveBoardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.annotation.SubscribeMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Live board", description = "Bay map and cars-in-service counter; live updates via STOMP over /ws")
@RestController
@RequestMapping("/api/reception/live-board")
@RequiredArgsConstructor
public class LiveBoardController {

    private final LiveBoardService liveBoardService;

    @Operation(summary = "Current bay map and counter; subscribe to /topic/bays and /topic/cars-in-service for updates")
    @GetMapping
    public LiveBoardResponse snapshot() {
        return liveBoardService.snapshot();
    }

    @SubscribeMapping(LiveBoardTopics.BAYS)
    public List<BayResponse> initialBays() {
        return liveBoardService.bays();
    }

    @SubscribeMapping(LiveBoardTopics.CARS_IN_SERVICE)
    public CarsInServiceCounterResponse initialCounter() {
        return liveBoardService.counter();
    }
}
