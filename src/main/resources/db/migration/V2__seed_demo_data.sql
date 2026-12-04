-- Mock data only. No real customer data.
insert into accounts (id, tenant_id, account_number, customer_name, msisdn, status, created_at)
values ('a0000000-0000-0000-0000-000000000001', 'tenant-alpha', 'ACC-1001', 'Amina Wanjiru', '+254700000101', 'ACTIVE', current_timestamp);
insert into accounts (id, tenant_id, account_number, customer_name, msisdn, status, created_at)
values ('a0000000-0000-0000-0000-000000000002', 'tenant-alpha', 'ACC-1002', 'Brian Otieno', '+254700000102', 'ACTIVE', current_timestamp);
insert into accounts (id, tenant_id, account_number, customer_name, msisdn, status, created_at)
values ('b0000000-0000-0000-0000-000000000001', 'tenant-bravo', 'ACC-2001', 'Chiamaka Eze', '+256700000201', 'ACTIVE', current_timestamp);
insert into accounts (id, tenant_id, account_number, customer_name, msisdn, status, created_at)
values ('b0000000-0000-0000-0000-000000000002', 'tenant-bravo', 'ACC-2002', 'Daudi Mwakyusa', '+256700000202', 'ACTIVE', current_timestamp);
