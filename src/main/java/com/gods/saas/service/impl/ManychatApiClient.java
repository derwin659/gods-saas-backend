package com.gods.saas.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.gods.saas.config.ManychatProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;

@Slf4j
@Component
public class ManychatApiClient {
    private final ManychatProperties properties;
    private final RestClient restClient;

    public ManychatApiClient(ManychatProperties properties) {
        this.properties = properties;
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(6));
        this.restClient = RestClient.builder()
                .baseUrl(properties.getApiBaseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    public Optional<Subscriber> findWhatsappSubscriber(String e164Phone) {
        JsonNode response = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/fb/subscriber/findBySystemField")
                        .queryParam("phone", e164Phone)
                        .build())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getApiKey().trim())
                .retrieve()
                .body(JsonNode.class);

        requireSuccess(response);
        JsonNode data = response.path("data");
        if (data.isMissingNode() || data.isNull() || data.isEmpty()) return Optional.empty();

        long subscriberId = data.path("id").asLong(-1);
        if (subscriberId <= 0) return Optional.empty();

        String requestedDigits = digits(e164Phone);
        String whatsappDigits = digits(data.path("whatsapp_phone").asText(""));
        String phoneDigits = digits(data.path("phone").asText(""));
        if (!requestedDigits.equals(whatsappDigits) && !requestedDigits.equals(phoneDigits)) {
            log.warn("MANYCHAT_CONTACT_PHONE_MISMATCH => subscriberId={}", subscriberId);
            return Optional.empty();
        }

        return Optional.of(new Subscriber(
                subscriberId,
                data.path("optin_whatsapp").asBoolean(false),
                hasCampaignConsent(data.path("custom_fields"))
        ));
    }

    public void addTag(long subscriberId, String tagName) {
        postTag("/fb/subscriber/addTagByName", subscriberId, tagName);
    }

    public void removeTag(long subscriberId, String tagName) {
        postTag("/fb/subscriber/removeTagByName", subscriberId, tagName);
    }

    private void postTag(String path, long subscriberId, String tagName) {
        ObjectNode body = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();
        body.put("subscriber_id", subscriberId);
        body.put("tag_name", tagName);

        JsonNode response = restClient.post()
                .uri(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getApiKey().trim())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        requireSuccess(response);
    }

    private boolean hasCampaignConsent(JsonNode fields) {
        if (!fields.isArray()) return false;
        for (JsonNode field : fields) {
            if (!properties.getWhatsappOptInField().equalsIgnoreCase(field.path("name").asText(""))) continue;
            JsonNode value = field.path("value");
            return value.asBoolean(false) || "true".equalsIgnoreCase(value.asText(""));
        }
        return false;
    }

    private void requireSuccess(JsonNode response) {
        if (response == null || !"success".equalsIgnoreCase(response.path("status").asText(""))) {
            throw new IllegalStateException("ManyChat API respondió con error.");
        }
    }

    private String digits(String phone) {
        return phone == null ? "" : phone.replaceAll("[^0-9]", "");
    }

    public record Subscriber(long id, boolean whatsappOptedIn, boolean campaignConsented) {
    }
}