package com.atlas.assist.repository;

import com.atlas.assist.domain.Account;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    /** Every lookup is tenant scoped; there is deliberately no findByAccountNumber alone. */
    Optional<Account> findByTenantIdAndAccountNumber(String tenantId, String accountNumber);
}
