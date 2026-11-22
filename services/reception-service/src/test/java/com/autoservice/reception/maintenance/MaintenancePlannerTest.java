package com.autoservice.reception.maintenance;

import com.autoservice.common.model.FuelType;
import com.autoservice.reception.dto.response.MaintenanceItemResponse;
import com.autoservice.reception.model.MaintenanceItem;
import com.autoservice.reception.model.MaintenanceSource;
import com.autoservice.reception.model.MaintenanceStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MaintenancePlannerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 22);

    private final MaintenancePlanner planner = new MaintenancePlanner();

    @Test
    void recommendsEveryWorkWhenTheCarHasNoHistory() {
        List<MaintenanceItemResponse> plan = planner.plan(FuelType.PETROL, 10000, 80000, TODAY, List.of());

        assertThat(plan).hasSize(MaintenanceItem.values().length)
                .allSatisfy(item -> assertThat(item.status()).isEqualTo(MaintenanceStatus.NO_DATA));
    }

    @Test
    void skipsEngineWorksForAnElectricCar() {
        List<MaintenanceItemResponse> plan = planner.plan(FuelType.ELECTRIC, 10000, 30000, TODAY, List.of());

        assertThat(plan).extracting(MaintenanceItemResponse::item)
                .doesNotContain(MaintenanceItem.ENGINE_OIL, MaintenanceItem.AIR_FILTER, MaintenanceItem.FUEL_FILTER)
                .contains(MaintenanceItem.CABIN_FILTER, MaintenanceItem.BRAKE_FLUID);
    }

    @Test
    void countsTheOilChangeFromTheLastOneWithTheIntervalOfTheCar() {
        List<ServiceRecord> history = List.of(service(MaintenanceItem.ENGINE_OIL, 50000, TODAY.minusMonths(3), true));

        assertThat(oil(planner.plan(FuelType.PETROL, 10000, 55000, TODAY, history)).status())
                .isEqualTo(MaintenanceStatus.OK);
        assertThat(oil(planner.plan(FuelType.PETROL, 10000, 59500, TODAY, history)))
                .satisfies(item -> {
                    assertThat(item.status()).isEqualTo(MaintenanceStatus.DUE_SOON);
                    assertThat(item.remainingKm()).isEqualTo(500);
                    assertThat(item.nextMileage()).isEqualTo(60000);
                });
        assertThat(oil(planner.plan(FuelType.PETROL, 10000, 61000, TODAY, history)))
                .satisfies(item -> {
                    assertThat(item.status()).isEqualTo(MaintenanceStatus.DUE);
                    assertThat(item.reason()).isEqualTo("Overdue by 1 000 km");
                });
        assertThat(oil(planner.plan(FuelType.PETROL, 5000, 55000, TODAY, history)).status())
                .isEqualTo(MaintenanceStatus.DUE);
    }

    @Test
    void warnsWhenTheOilFilterWasNotReplacedLastTime() {
        List<ServiceRecord> history = List.of(service(MaintenanceItem.ENGINE_OIL, 50000, TODAY.minusMonths(1), false));

        assertThat(oil(planner.plan(FuelType.DIESEL, 10000, 52000, TODAY, history)).note())
                .isEqualTo("Oil filter was not replaced last time");
    }

    @Test
    void makesTheAntifreezeDueAfterTwoYearsEvenWithLowMileage() {
        List<ServiceRecord> history = List.of(
                service(MaintenanceItem.ANTIFREEZE, 40000, TODAY.minusYears(2).minusDays(1), true));

        MaintenanceItemResponse antifreeze = find(planner.plan(FuelType.PETROL, 10000, 45000, TODAY, history),
                MaintenanceItem.ANTIFREEZE);

        assertThat(antifreeze.status()).isEqualTo(MaintenanceStatus.DUE);
        assertThat(antifreeze.reason()).startsWith("24 months passed");
    }

    @Test
    void replacesTheAirFilterEverySecondOilChange() {
        List<ServiceRecord> history = List.of(
                service(MaintenanceItem.AIR_FILTER, 40000, TODAY.minusMonths(5), true),
                service(MaintenanceItem.ENGINE_OIL, 45000, TODAY.minusMonths(3), true),
                service(MaintenanceItem.ENGINE_OIL, 50000, TODAY.minusMonths(1), true));

        MaintenanceItemResponse air = find(planner.plan(FuelType.PETROL, 5000, 51000, TODAY, history),
                MaintenanceItem.AIR_FILTER);

        assertThat(air.status()).isEqualTo(MaintenanceStatus.DUE);
        assertThat(air.reason()).isEqualTo("2 oil changes since the last replacement");
    }

    @Test
    void usesTheLatestRecordAndPrefersTheServiceOverAnEnteredValue() {
        List<ServiceRecord> history = List.of(
                new ServiceRecord(MaintenanceItem.BRAKE_FLUID, 20000, TODAY.minusYears(1), null,
                        MaintenanceSource.RECORDED, true),
                service(MaintenanceItem.BRAKE_FLUID, 30000, TODAY.minusMonths(2), true),
                new ServiceRecord(MaintenanceItem.BRAKE_FLUID, 30000, TODAY.minusMonths(2), null,
                        MaintenanceSource.RECORDED, true));

        MaintenanceItemResponse brakeFluid = find(planner.plan(FuelType.PETROL, 10000, 35000, TODAY, history),
                MaintenanceItem.BRAKE_FLUID);

        assertThat(brakeFluid.lastMileage()).isEqualTo(30000);
        assertThat(brakeFluid.source()).isEqualTo(MaintenanceSource.SERVICE);
        assertThat(brakeFluid.nextMileage()).isEqualTo(70000);
        assertThat(brakeFluid.status()).isEqualTo(MaintenanceStatus.OK);
    }

    private ServiceRecord service(MaintenanceItem item, int mileage, LocalDate date, boolean oilFilter) {
        return new ServiceRecord(item, mileage, date, 1L, MaintenanceSource.SERVICE, oilFilter);
    }

    private MaintenanceItemResponse oil(List<MaintenanceItemResponse> plan) {
        return find(plan, MaintenanceItem.ENGINE_OIL);
    }

    private MaintenanceItemResponse find(List<MaintenanceItemResponse> plan, MaintenanceItem item) {
        return plan.stream().filter(candidate -> candidate.item() == item).findFirst().orElseThrow();
    }
}
