package com.autoservice.parts.service;

import com.autoservice.parts.repository.SparePartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class LowStockStartupRunner {

    private final SparePartRepository sparePartRepository;
    private final StockMonitor stockMonitor;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void checkStockOnStartup() {
        var lowStock = sparePartRepository.findLowStock();
        log.info("Startup stock check: {} part(s) below minimum level", lowStock.size());
        stockMonitor.check(lowStock);
    }
}
