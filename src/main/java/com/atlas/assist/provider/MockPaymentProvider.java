package com.atlas.assist.provider;

import com.atlas.assist.domain.PaymentOutcome;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Deterministic in-memory provider. Results are scripted per tenant, account and reference,
 * so the same reference can mean different things for different tenants. Anything not scripted
 * for a valid account is NOT_FOUND.
 */
@Component
public class MockPaymentProvider implements PaymentProvider {

    private record Scripted(ProviderResult result, boolean unavailable) {
    }

    private final Map<String, Scripted> script = new HashMap<>();

    public MockPaymentProvider() {
        // tenant-alpha / ACC-1001
        put("tenant-alpha", "ACC-1001", "REF-1001", new Scripted(ProviderResult.applied("TOK-ALPHA-48213907"), false));
        put("tenant-alpha", "ACC-1001", "REF-1002", new Scripted(ProviderResult.applied(null), false));
        put("tenant-alpha", "ACC-1001", "REF-1003", new Scripted(ProviderResult.of(PaymentOutcome.PENDING), false));
        // Reversed payment that still carries a stale token upstream: the service must never expose it.
        put("tenant-alpha", "ACC-1001", "REF-1004",
                new Scripted(new ProviderResult(PaymentOutcome.REVERSED, "TOK-STALE-0001"), false));
        put("tenant-alpha", "ACC-1001", "REF-1005", new Scripted(null, true));
        // tenant-alpha / ACC-1002
        put("tenant-alpha", "ACC-1002", "REF-2001", new Scripted(ProviderResult.applied("TOK-ALPHA-77120054"), false));

        // tenant-bravo: REF-1001 exists here too, but means something different
        put("tenant-bravo", "ACC-2001", "REF-1001", new Scripted(ProviderResult.of(PaymentOutcome.PENDING), false));
        put("tenant-bravo", "ACC-2001", "REF-3001", new Scripted(ProviderResult.applied("TOK-BRAVO-90311842"), false));
        put("tenant-bravo", "ACC-2002", "REF-3002", new Scripted(ProviderResult.applied(null), false));
    } 

    @Override
    public ProviderResult lookup(String tenantId, String accountNumber, String paymentReference) {
        Scripted scripted = script.get(key(tenantId, accountNumber, paymentReference));
        if (scripted == null) {
            return ProviderResult.of(PaymentOutcome.NOT_FOUND);
        }
        if (scripted.unavailable()) {
            throw new ProviderUnavailableException("Mock provider timeout");
        }
        return scripted.result();
    }

    private void put(String tenantId, String account, String reference, Scripted scripted) {
        script.put(key(tenantId, account, reference), scripted);
    }

    private static String key(String tenantId, String account, String reference) {
        return tenantId + "|" + account + "|" + reference;
    }
}
