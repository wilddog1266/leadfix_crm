create table devices (
    id         bigserial primary key,
    company_id bigint       not null references companies(id),
    client_id  bigint       not null references clients(id) on delete cascade,
    category   varchar(80),
    brand      varchar(80),
    model      varchar(120),
    serial_number varchar(120),
    imei       varchar(30),
    color      varchar(40),
    notes      varchar(2000),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index idx_devices_company on devices (company_id);
create index idx_devices_client on devices (client_id);
create index idx_devices_company_client on devices (company_id, client_id);

alter table leads add column device_id bigint references devices(id) on delete set null;
create index idx_leads_device on leads (device_id);
