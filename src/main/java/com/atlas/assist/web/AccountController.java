package com.atlas.assist.web;

import com.atlas.assist.security.TenantContext;
import com.atlas.assist.service.AccountService;
import com.atlas.assist.web.dto.AccountResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "Accounts")
public class AccountController {

    private final AccountService service;

    public AccountController(AccountService service) {
        this.service = service;
    }

    @GetMapping("/{accountNumber}")
    @Operation(summary = "Find a customer account (own tenant only; other tenants get 404)")
    public AccountResponse get(@PathVariable String accountNumber) {
        return service.find(TenantContext.require(), accountNumber);
    }
}
