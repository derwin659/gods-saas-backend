package com.gods.saas.service.impl.impl;

import com.gods.saas.domain.dto.request.ReportPaymentRequest;
import com.gods.saas.domain.dto.request.AppStorePurchaseVerifyRequest;
import com.gods.saas.domain.dto.request.SubscriptionCheckoutRequest;
import com.gods.saas.domain.dto.response.AppStoreProductResponse;
import com.gods.saas.domain.dto.response.SubscriptionCheckoutResponse;
import com.gods.saas.domain.dto.response.SubscriptionCurrentResponse;
import com.gods.saas.domain.dto.response.SubscriptionPlanPriceResponse;
import com.gods.saas.domain.model.Subscription;
import com.gods.saas.domain.model.SubscriptionPayment;

import java.util.List;

public interface SubscriptionService {

    Subscription getCurrentSubscriptionOrThrow(Long tenantId);

    void validateSubscriptionActive(Long tenantId);

    void validateBranchLimit(Long tenantId);

    void validateBarberLimit(Long tenantId);

    void validateAdminLimit(Long tenantId);

    Subscription createStarterTrial(Long tenantId);

    int expireTrials();

    Subscription changePlan(Long tenantId, String plan);

    SubscriptionCurrentResponse getCurrentSubscriptionResponse(Long tenantId);

    List<SubscriptionPlanPriceResponse> getPlanPrices(Long tenantId);

    List<AppStoreProductResponse> getAppStoreProducts();

    SubscriptionCurrentResponse verifyAppStorePurchase(Long tenantId, AppStorePurchaseVerifyRequest request);

    SubscriptionCheckoutResponse createInternationalCheckout(Long tenantId, SubscriptionCheckoutRequest request);

    SubscriptionPayment reportManualPayment(Long tenantId, ReportPaymentRequest request);

    Subscription approveManualPayment(Long paymentId, Long reviewedByUserId);



    SubscriptionPayment rejectManualPayment(Long paymentId, Long reviewedByUserId, String reason);
}

