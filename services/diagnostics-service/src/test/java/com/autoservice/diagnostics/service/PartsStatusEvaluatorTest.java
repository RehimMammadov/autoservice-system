package com.autoservice.diagnostics.service;

import com.autoservice.common.event.parts.PartLine;
import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.entity.FaultPart;
import com.autoservice.diagnostics.repository.VisitPartRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PartsStatusEvaluatorTest {

    private final PartsStatusEvaluator evaluator = new PartsStatusEvaluator(Mockito.mock(VisitPartRepository.class));

    @Test
    void sumsTheSamePartOverEveryFaultInTheOrderOfTheFaults() {
        Fault brakes = fault(new FaultPart("PAD-01", "Brake pads", 1), new FaultPart("DSC-01", "Brake disc", 2));
        Fault service = fault(new FaultPart("OIL-01", "Engine oil 5W-30", 5), new FaultPart("PAD-01", "Brake pads", 1));

        assertThat(evaluator.parts(List.of(brakes, service))).containsExactly(
                new PartLine("PAD-01", 2),
                new PartLine("DSC-01", 2),
                new PartLine("OIL-01", 5));
    }

    @Test
    void needsNoPartsForWorksWithoutParts() {
        assertThat(evaluator.parts(List.of(fault()))).isEmpty();
    }

    private Fault fault(FaultPart... parts) {
        Fault fault = new Fault();
        fault.getParts().addAll(List.of(parts));
        return fault;
    }
}
