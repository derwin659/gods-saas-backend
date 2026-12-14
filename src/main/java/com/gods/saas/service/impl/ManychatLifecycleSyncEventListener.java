package com.gods.saas.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class ManychatLifecycleSyncEventListener {
    private final ManychatCampaignSyncService campaignSyncService;

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handle(ManychatLifecycleSyncRequestedEvent event) {
        if (event == null || event.tenantId() == null) return;
        try {
            campaignSyncService.syncTenantLifecycle(event.tenantId());
        } catch (Exception ex) {
            // ManyChat is optional and must never break signup or payment processing.
            log.error("MANYCHAT_LIFECYCLE_SYNC_FAILED => tenantId={}", event.tenantId(), ex);
        }
    }
}