package com.gods.saas.job;

import com.gods.saas.service.impl.impl.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class SubscriptionExpirationJob {

    private final SubscriptionService subscriptionService;

    @Scheduled(cron = "0 0 * * * *")
    public void expireTrialsHourly() {
        int total = subscriptionService.expireTrials();
        if (total > 0) {
            log.info("Trials de 7 dias vencidos procesados: {}", total);
        }
    }
}
