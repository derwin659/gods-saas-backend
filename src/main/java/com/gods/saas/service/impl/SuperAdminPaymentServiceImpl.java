package com.gods.saas.service.impl;

import com.gods.saas.domain.dto.request.ApprovesPaymentRequest;
import com.gods.saas.domain.dto.request.RejectPaymentRequest;
import com.gods.saas.domain.dto.response.SuperAdminPaymentResponse;
import com.gods.saas.domain.model.Subscription;
import com.gods.saas.domain.model.SubscriptionPayment;
import com.gods.saas.domain.model.Tenant;
import com.gods.saas.domain.repository.SubscriptionPaymentRepository;
import com.gods.saas.domain.repository.SubscriptionRepository;
import com.gods.saas.domain.repository.TenantRepository;
import com.gods.saas.service.impl.impl.SuperAdminPaymentService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class SuperAdminPaymentServiceImpl implements SuperAdminPaymentService {

    private static final String DEFAULT_TIMEZONE = "America/Lima";

    private final SubscriptionPaymentRepository paymentRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final TenantRepository tenantRepository;
    private final SubscriptionPlanPricingService pricingService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<SuperAdminPaymentResponse> findPending() {
        return paymentRepository.findByStatusOrderByCreatedAtDesc("PENDING_REVIEW")
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SuperAdminPaymentResponse> findAll() {
        return paymentRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public void approve(Long paymentId, ApprovesPaymentRequest request) {
        SubscriptionPayment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new EntityNotFoundException("Pago no encontrado: " + paymentId));

        if (!"PENDING_REVIEW".equalsIgnoreCase(payment.getStatus())) {
            throw new IllegalStateException("Solo se pueden aprobar pagos en estado PENDING");
        }

        Tenant tenant = tenantRepository.findById(payment.getTenantId())
                .orElseThrow(() -> new EntityNotFoundException("Tenant no encontrado: " + payment.getTenantId()));

        Subscription subscription = subscriptionRepository.findByTenantId(tenant.getId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "SuscripciÃ³n no encontrada para tenant: " + tenant.getId()
                ));

        String requestedPlan = SubscriptionPlanCatalog.normalize(upperOrFallback(payment.getRequestedPlan(), subscription.getPlan()));
        String requestedBillingCycle = upperOrFallback(
                payment.getRequestedBillingCycle(),
                subscription.getBillingCycle()
        );

        LocalDateTime now = nowLima();

        payment.setStatus("APPROVED");
        payment.setReviewedAt(now);
        payment.setReviewedByUserId(
                request != null && request.getApprovedBy() != null && !request.getApprovedBy().isBlank()
                        ? 1L
                        : null
        );

        if (request != null && request.getNotes() != null && !request.getNotes().isBlank()) {
            payment.setNotes(request.getNotes());
        }

        paymentRepository.save(payment);

        subscription.setPlan(requestedPlan);
        subscription.setBillingCycle(requestedBillingCycle);
        subscription.setTrial(false);
        subscription.setEstado("ACTIVE");
        subscription.setFechaInicio(now);
        subscription.setFechaRenovacion(calculateEndDate(now, requestedBillingCycle));
        subscription.setFechaFin(calculateEndDate(now, requestedBillingCycle));
        subscription.setObservaciones("SuscripciÃ³n activada por aprobaciÃ³n de pago");

        if (payment.getAmount() != null) {
            subscription.setPrecioMensual(
                    resolveMonthlyPriceFromPayment(payment.getAmount(), requestedBillingCycle)
            );
        }

        subscription.setCurrency(pricingService.resolveTenantCurrency(tenant.getId(), tenant, subscription.getCurrency()));
        applyPlanLimits(subscription, requestedPlan);
        subscriptionRepository.save(subscription);
        eventPublisher.publishEvent(new ManychatLifecycleSyncRequestedEvent(tenant.getId()));

        tenant.setActive(true);
        tenant.setFechaActualizacion(now);
        tenantRepository.save(tenant);
    }

    @Override
    public void reject(Long paymentId, RejectPaymentRequest request) {
        SubscriptionPayment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new EntityNotFoundException("Pago no encontrado: " + paymentId));

        if (!"PENDING_REVIEW".equalsIgnoreCase(payment.getStatus())) {
            throw new IllegalStateException("Solo se pueden rechazar pagos en estado PENDING");
        }

        LocalDateTime now = nowLima();

        payment.setStatus("REJECTED");
        payment.setReviewedAt(now);
        payment.setReviewedByUserId(
                request != null && request.getRejectedBy() != null && !request.getRejectedBy().isBlank()
                        ? 1L
                        : null
        );
        payment.setRejectionReason(request != null ? request.getReason() : null);

        paymentRepository.save(payment);
    }

    private SuperAdminPaymentResponse mapToResponse(SubscriptionPayment payment) {
        Tenant tenant = null;
        if (payment.getTenantId() != null) {
            tenant = tenantRepository.findById(payment.getTenantId()).orElse(null);
        }

        Subscription subscription = payment.getTenantId() == null
                ? null
                : subscriptionRepository.findByTenantId(payment.getTenantId()).orElse(null);

        return SuperAdminPaymentResponse.builder()
                .paymentId(payment.getId())
                .tenantId(payment.getTenantId())
                .businessName(tenant != null ? tenant.getNombre() : null)
                .plan(payment.getRequestedPlan())
                .billingCycle(payment.getRequestedBillingCycle())
                .amount(payment.getAmount())
                .currency(payment.getProviderCurrency() != null && !payment.getProviderCurrency().isBlank()
                        ? payment.getProviderCurrency()
                        : subscription != null ? subscription.getCurrency() : null)
                .operationNumber(payment.getOperationNumber())
                .payerName(payment.getPayerName())
                .status(payment.getStatus())
                .createdAt(payment.getCreatedAt())
                .build();
    }

    private String upperOrFallback(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim().toUpperCase();
    }

    private LocalDateTime calculateEndDate(LocalDateTime start, String billingCycle) {
        return switch (upperOrFallback(billingCycle, "MONTHLY")) {
            case "SEMIANNUAL" -> start.plusMonths(6);
            case "ANNUAL", "YEARLY" -> start.plusYears(1);
            default -> start.plusMonths(1);
        };
    }

    private Double resolveMonthlyPriceFromPayment(BigDecimal amount, String billingCycle) {
        BigDecimal monthly = switch (upperOrFallback(billingCycle, "MONTHLY")) {
            case "SEMIANNUAL" -> amount.divide(BigDecimal.valueOf(6), 2, RoundingMode.HALF_UP);
            case "ANNUAL", "YEARLY" -> amount.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
            default -> amount;
        };

        return monthly.doubleValue();
    }

    private void applyPlanLimits(Subscription subscription, String plan) {
        SubscriptionPlanCatalog.applyTo(
                subscription,
                plan,
                subscription.getPrecioMensual() == null ? 0D : subscription.getPrecioMensual()
        );
    }

    private LocalDateTime nowLima() {
        return LocalDateTime.now(ZoneId.of(DEFAULT_TIMEZONE));
    }
}
