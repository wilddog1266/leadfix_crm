create table clients (
    id bigserial primary key,
    company_id bigint not null references companies(id) on delete cascade,
    full_name varchar(150) not null,
    phone varchar(50) not null,
    email varchar(255),
    source varchar(100),
    comment varchar(1000),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint uq_clients_company_phone unique (company_id, phone)
);

create index idx_clients_company_id on clients(company_id);
create index idx_clients_company_full_name on clients(company_id, full_name);
