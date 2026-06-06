create table leads (
    id bigserial primary key,
    company_id bigint not null references companies(id) on delete cascade,
    client_id bigint not null references clients(id) on delete restrict,
    assigned_user_id bigint references users(id) on delete set null,
    title varchar(150) not null,
    description varchar(3000),
    status varchar(40) not null,
    priority varchar(20) not null,
    estimated_price numeric(12, 2),
    final_price numeric(12, 2),
    due_date timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    closed_at timestamptz,
    constraint ck_leads_status check (status in ('NEW', 'IN_PROGRESS', 'WAITING_FOR_CLIENT', 'READY', 'COMPLETED', 'CANCELLED')),
    constraint ck_leads_priority check (priority in ('LOW', 'MEDIUM', 'HIGH', 'URGENT')),
    constraint ck_leads_estimated_price_non_negative check (estimated_price is null or estimated_price >= 0),
    constraint ck_leads_final_price_non_negative check (final_price is null or final_price >= 0)
);

create index idx_leads_company_id on leads(company_id);
create index idx_leads_company_status on leads(company_id, status);
create index idx_leads_company_assigned_user on leads(company_id, assigned_user_id);
create index idx_leads_company_created_at on leads(company_id, created_at);
create index idx_leads_company_due_date on leads(company_id, due_date);
