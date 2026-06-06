alter table clients
    add column archived            boolean      not null default false,
    add column archived_at         timestamptz,
    add column archived_reason     varchar(500),
    add column archived_by_user_id bigint references users(id);

alter table leads
    add column archived        boolean not null default false,
    add column archived_at     timestamptz,
    add column archived_reason varchar(500);

alter table reminders
    add column archived        boolean not null default false,
    add column archived_at     timestamptz,
    add column archived_reason varchar(500);

create index idx_clients_company_archived on clients (company_id, archived);
create index idx_leads_client_archived    on leads    (client_id, archived);
create index idx_reminders_archived       on reminders (company_id, archived);
