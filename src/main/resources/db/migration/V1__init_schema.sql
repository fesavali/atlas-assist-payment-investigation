create table accounts (
    id              uuid                     primary key,
    tenant_id       varchar(64)              not null,
    account_number  varchar(32)              not null,
    customer_name   varchar(120)             not null,
    msisdn          varchar(20)              not null,
    status          varchar(16)              not null,
    created_at      timestamp with time zone not null,
    constraint uq_accounts_tenant_number unique (tenant_id, account_number),
    constraint ck_accounts_status check (status in ('ACTIVE', 'SUSPENDED', 'CLOSED'))
);

create table payment_investigations (
    id                 uuid                     primary key,
    tenant_id          varchar(64)              not null,
    account_id         uuid                     not null,
    account_number     varchar(32)              not null,
    payment_reference  varchar(40)              not null,
    payment_outcome    varchar(24)              not null,
    action             varchar(16)              not null,
    eligible_case_type varchar(32),
    created_at         timestamp with time zone not null,
    constraint fk_investigations_account foreign key (account_id) references accounts (id),
    constraint ck_investigations_outcome check (payment_outcome in
        ('APPLIED', 'PENDING', 'REVERSED', 'NOT_FOUND', 'PROVIDER_UNAVAILABLE')),
    constraint ck_investigations_action check (action in
        ('RETURN_TOKEN', 'WAIT', 'RETRY_LATER', 'CREATE_CASE')),
    constraint ck_investigations_case_type check (eligible_case_type is null or eligible_case_type in
        ('TOKEN_MISSING_REVIEW', 'REVERSED_PAYMENT_REVIEW', 'MISSING_PAYMENT'))
);

create index ix_investigations_tenant on payment_investigations (tenant_id, created_at);

create table support_cases (
    id                  uuid                     primary key,
    tenant_id           varchar(64)              not null,
    investigation_id    uuid                     not null,
    account_number      varchar(32)              not null,
    payment_reference   varchar(40)              not null,
    case_type           varchar(32)              not null,
    status              varchar(16)              not null,
    notes               varchar(500),
    idempotency_key     varchar(64)              not null,
    request_hash        varchar(64)              not null,
    notification_status varchar(16)              not null,
    created_at          timestamp with time zone not null,
    constraint fk_cases_investigation foreign key (investigation_id) references payment_investigations (id),
    -- a retry with the same key can never create a second case
    constraint uq_cases_tenant_idempotency unique (tenant_id, idempotency_key),
    -- one case per investigation, even when two different keys race
    constraint uq_cases_tenant_investigation unique (tenant_id, investigation_id),
    constraint ck_cases_type check (case_type in
        ('TOKEN_MISSING_REVIEW', 'REVERSED_PAYMENT_REVIEW', 'MISSING_PAYMENT')),
    constraint ck_cases_status check (status in ('OPEN', 'IN_PROGRESS', 'RESOLVED', 'CLOSED')),
    constraint ck_cases_notification check (notification_status in ('PENDING', 'SENT', 'FAILED'))
);

create index ix_cases_tenant_created on support_cases (tenant_id, created_at);
