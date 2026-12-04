package com.atlas.assist.provider;

public interface PaymentProvider {

    /**
     * Looks up a payment for one account of one tenant.
     *
     * @throws ProviderUnavailableException when the provider cannot answer
     */
    ProviderResult lookup(String tenantId, String accountNumber, String paymentReference);
}
