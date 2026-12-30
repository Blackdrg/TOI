package com.finops.platform.surveillance;

import java.time.LocalTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled surveillance scanner for persisted order lifecycle events.
 */
@Component
public class SurveillanceScheduler {

    private final SurveillanceService surveillanceService;
    private final LocalTime marketCloseUtc;
    private final double unusualVolumeZThreshold;
    private final String schedulerActor;

    public SurveillanceScheduler(
            SurveillanceService surveillanceService,
            @Value("${finops.surveillance.market-close-utc:21:00:00}") String marketCloseUtc,
            @Value("${finops.surveillance.unusual-volume-z:3.0}") double unusualVolumeZThreshold,
            @Value("${finops.scheduler.actor:svc_scheduler}") String schedulerActor) {
        this.surveillanceService = surveillanceService;
        this.marketCloseUtc = LocalTime.parse(marketCloseUtc);
        this.unusualVolumeZThreshold = unusualVolumeZThreshold;
        this.schedulerActor = schedulerActor;
    }

    @Scheduled(fixedDelayString = "${finops.surveillance.scan-interval-ms:60000}")
    public int scanPending() {
        List<SurveillanceCase> opened = surveillanceService.scanPendingOrderEvents(
                List.of(), marketCloseUtc, unusualVolumeZThreshold, schedulerActor);
        return opened.size();
    }
}
