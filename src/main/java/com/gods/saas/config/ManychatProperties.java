package com.gods.saas.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Set;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "manychat")
public class ManychatProperties {
    private boolean enabled;
    private String apiKey = "";
    private String apiBaseUrl = "https://api.manychat.com";
    private String whatsappOptInField = "GODS_WHATSAPP_ONBOARDING_OPT_IN";
    private String trialStartTag = "GODS_TRIAL_START";
    private String trialActiveTag = "GODS_TRIAL_ACTIVE";
    private String subscriptionActiveTag = "GODS_SUBSCRIPTION_ACTIVE";
    private String trialStoppedTag = "GODS_TRIAL_STOPPED";

    public boolean configured() {
        if (!enabled || apiKey == null || apiKey.isBlank()) return false;
        try {
            URI uri = URI.create(apiBaseUrl == null ? "" : apiBaseUrl.trim());
            Set<String> tags = Set.of(trialStartTag, trialActiveTag, subscriptionActiveTag, trialStoppedTag);
            return "https".equalsIgnoreCase(uri.getScheme())
                    && "api.manychat.com".equalsIgnoreCase(uri.getHost())
                    && (uri.getPath().isEmpty() || "/".equals(uri.getPath()))
                    && uri.getUserInfo() == null
                    && uri.getQuery() == null
                    && uri.getFragment() == null
                    && whatsappOptInField != null && !whatsappOptInField.isBlank()
                    && tags.stream().noneMatch(value -> value == null || value.isBlank())
                    && tags.size() == 4;
        } catch (RuntimeException invalid) {
            return false;
        }
    }
}