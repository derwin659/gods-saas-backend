package com.gods.saas.service.impl;

import com.gods.saas.config.ManychatProperties;
import com.gods.saas.domain.model.AppUser;
import com.gods.saas.domain.model.Subscription;
import com.gods.saas.domain.repository.AppUserRepository;
import com.gods.saas.domain.repository.SuscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class ManychatCampaignSyncService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Lima");
    private static final String TRIAL_STATUS = "TRIAL";
    private static final String ACTIVE_STATUS = "ACTIVE";

    private final ManychatProperties properties;
    private final ManychatApiClient manychatApiClient;
    private final AppUserRepository appUserRepository;
    private final SuscriptionRepository subscriptionRepository;
    private final InternationalPhoneService internationalPhoneService;

    public void syncTenantLifecycle(Long tenantId) {
        if (tenantId == null || !properties.configured()) return;

        Subscription subscription = subscriptionRepository
                .findTopByTenantIdOrderBySubIdDesc(tenantId)
                .orElse(null);
        if (subscription == null) {
            log.warn("MANYCHAT_SYNC_SKIPPED => tenantId={} subscription missing", tenantId);
            return;
        }

        AppUser owner = appUserRepository.findFirstByTenantIdAndRolOrderByIdAsc(tenantId, "OWNER")
                .filter(user -> Boolean.TRUE.equals(user.getActivo()))
                .orElse(null);
        if (owner == null || owner.getTenant() == null) {
            log.warn("MANYCHAT_SYNC_SKIPPED => tenantId={} owner missing", tenantId);
            return;
        }

        String rawPhone = owner.getWhatsappVerifiedPhone();
        if (rawPhone == null || rawPhone.isBlank()) rawPhone = owner.getPhone();
        if (rawPhone == null || rawPhone.isBlank()) {
            log.info("MANYCHAT_SYNC_SKIPPED => tenantId={} owner has no phone", tenantId);
            return;
        }

        String phone;
        try {
            phone = internationalPhoneService.normalize(owner.getTenant(), rawPhone).e164();
        } catch (RuntimeException invalidPhone) {
            log.info("MANYCHAT_SYNC_SKIPPED => tenantId={} owner phone is not valid", tenantId);
            return;
        }

        ManychatApiClient.Subscriber contact = manychatApiClient.findWhatsappSubscriber(phone).orElse(null);
        if (contact == null) {
            log.info("MANYCHAT_SYNC_SKIPPED => tenantId={} no matching ManyChat contact", tenantId);
            return;
        }

        if (isActiveTrial(subscription)) {
            syncTrial(contact);
            return;
        }

        syncNonTrial(contact, subscription);
    }

    private void syncTrial(ManychatApiClient.Subscriber contact) {
        if (!contact.whatsappOptedIn() || !contact.campaignConsented()) {
            manychatApiClient.removeTag(contact.id(), properties.getTrialStartTag());
            manychatApiClient.removeTag(contact.id(), properties.getTrialActiveTag());
            log.info("MANYCHAT_TRIAL_SKIPPED => contact lacks WhatsApp campaign consent");
            return;
        }

        // Remove and re-add the trigger tag so a newly approved trial can restart the sequence.
        manychatApiClient.removeTag(contact.id(), properties.getTrialStartTag());
        manychatApiClient.removeTag(contact.id(), properties.getTrialStoppedTag());
        manychatApiClient.removeTag(contact.id(), properties.getSubscriptionActiveTag());
        manychatApiClient.addTag(contact.id(), properties.getTrialActiveTag());
        manychatApiClient.addTag(contact.id(), properties.getTrialStartTag());
    }

    private void syncNonTrial(ManychatApiClient.Subscriber contact, Subscription subscription) {
        manychatApiClient.removeTag(contact.id(), properties.getTrialStartTag());
        manychatApiClient.removeTag(contact.id(), properties.getTrialActiveTag());

        if (ACTIVE_STATUS.equalsIgnoreCase(value(subscription.getEstado())) && !subscription.isTrial()) {
            manychatApiClient.removeTag(contact.id(), properties.getTrialStoppedTag());
            manychatApiClient.addTag(contact.id(), properties.getSubscriptionActiveTag());
            return;
        }

        manychatApiClient.removeTag(contact.id(), properties.getSubscriptionActiveTag());
        manychatApiClient.addTag(contact.id(), properties.getTrialStoppedTag());
    }

    private boolean isActiveTrial(Subscription subscription) {
        if (!TRIAL_STATUS.equalsIgnoreCase(value(subscription.getEstado())) || !subscription.isTrial()) return false;
        LocalDateTime endsAt = subscription.getFechaFin();
        return endsAt == null || endsAt.isAfter(LocalDateTime.now(BUSINESS_ZONE));
    }

    private String value(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}