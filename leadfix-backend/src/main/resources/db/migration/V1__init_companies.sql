create table companies (
    id bigserial primary key,
    name varchar(150) not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);
