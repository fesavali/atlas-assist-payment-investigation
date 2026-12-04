package com.atlas.assist.service;

import com.atlas.assist.domain.Account;
import com.atlas.assist.domain.PaymentInvestigation;
import com.atlas.assist.error.ApiException;
import com.atlas.assist.provider.PaymentProvider;
import com.atlas.assist.provider.ProviderResult;
import com.atlas.assist.provider.ProviderUnavailableException;
import com.atlas.assist.repository.AccountRepository;
import com.atlas.assist.repository.PaymentInvestigationRepository;
import com.atlas.assist.util.Inputs;
import com.atlas.assist.util.LogSanitizer;
import com.atlas.assist.web.dto.InvestigationRequest;
import com.atlas.assist.web.dto.InvestigationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class InvestigationService {

    private static final Logger log = LoggerFactory.getLogger(InvestigationService.class);

    private final AccountRepository accounts;
    private final PaymentInvestigationRepository investigations;
    private final PaymentProvider provider;

    public InvestigationService(AccountRepository accounts,
                                PaymentInvestigationRepository investigations,
                                PaymentProvider provider) {
        this.accounts = accounts;
        this.investigations = investigations;
        this.provider = provider;
    }

    // Not transactional on purpose: the provider call must not hold a database connection.
    public InvestigationResponse investigate(String tenantId, InvestigationRequest request) {
        String accountNumber = Inputs.accountNumber(request.accountNumber());
        String reference = Inputs.paymentReference(request.paymentReference());

        Account account = accounts.findByTenantIdAndAccountNumber(tenantId, accountNumber)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND", "Account not found"));

        InvestigationPolicy.Decision decision;
        String token = null;
        try {
            ProviderResult result = provider.lookup(tenantId, accountNumber, reference);
            decision = InvestigationPolicy.decide(result);
            if (decision.exposeToken()) {
                token = result.token();
            }
        } catch (ProviderUnavailableException e) {
            log.warn("Payment provider unavailable tenant={} account={}", tenantId, LogSanitizer.mask(accountNumber));
            decision = InvestigationPolicy.providerUnavailable();
        }

        PaymentInvestigation saved = investigations.save(new PaymentInvestigation(
                tenantId, account, reference, decision.outcome(), decision.action(), decision.caseType()));

        log.info("Investigation done id={} tenant={} account={} outcome={} action={}",
                saved.getId(), tenantId, LogSanitizer.mask(accountNumber), decision.outcome(), decision.action());

        return InvestigationResponse.from(saved, token, decision.message());
    }
}
