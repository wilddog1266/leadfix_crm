create table users (
    id bigserial primary key,
    company_id bigint not null references companies(id) on delete cascade,
    email varchar(255) not null,
    password_hash varchar(255) not null,
    full_name varchar(100) not null,
    role varchar(30) not null,
    enabled boolean not null default true,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint uq_users_email unique (email),
    constraint ck_users_role check (role in ('OWNER', 'MANAGER', 'EMPLOYEE'))
);

create index idx_users_company_id on users(company_id);
