package com.autoservice.billing.controller;

import com.autoservice.billing.dto.response.DeadLetterResponse;
import com.autoservice.billing.service.DeadLetterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Dead letters", description = "Billing commands that failed after all retries")
@RestController
@RequestMapping("/api/billing/dead-letters")
@RequiredArgsConstructor
public class DeadLetterController {

    private final DeadLetterService deadLetterService;

    @Operation(summary = "Number of failed messages in every billing dead-letter queue")
    @GetMapping
    public List<DeadLetterResponse> overview() {
        return deadLetterService.overview();
    }

    @Operation(summary = "Move failed messages back to the work queue, showing why they failed")
    @PostMapping("/{queue}/replay")
    public DeadLetterResponse replay(@PathVariable String queue,
                                     @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        return deadLetterService.replay(queue, limit);
    }
}
