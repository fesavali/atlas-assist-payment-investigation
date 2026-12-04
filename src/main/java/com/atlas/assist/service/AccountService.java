package com.atlas.assist.service;

import com.atlas.assist.domain.Account;
import com.atlas.assist.error.ApiException;
import com.atlas.assist.repository.AccountRepository;
import com.atlas.assist.util.Inputs;
import com.atlas.assist.web.dto.AccountResponse;
import org.springframework.stereotype.Service;

@Service
public class AccountService {

    private final AccountRepository accounts;

    public AccountService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public AccountResponse find(String tenantId, String rawAccountNumber) {
        String accountNumber = Inputs.accountNumber(rawAccountNumber);
        Account account = accounts.findByTenantIdAndAccountNumber(tenantId, accountNumber)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND", "Account not found"));
        return new AccountResponse(account.getAccountNumber(), account.getCustomerName(),
                account.getStatus().name(), maskPhone(account.getMsisdn()));
    }

    static String maskPhone(String msisdn) {
        if (msisdn == null || msisdn.length() <= 3) {
            return "***";
        }
        return "*".repeat(msisdn.length() - 3) + msisdn.substring(msisdn.length() - 3);
    }
}
