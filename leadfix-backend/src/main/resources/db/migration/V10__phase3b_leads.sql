drop index if exists idx_leads_company_assigned_user;
drop index if exists idx_leads_company_due_date;

alter table leads drop constraint if exists ck_leads_status;
alter table leads drop constraint if exists ck_leads_priority;
alter table leads drop constraint if exists ck_leads_estimated_price_non_negative;
alter table leads drop constraint if exists ck_leads_final_price_non_negative;

alter table leads alter column client_id drop not null;
alter table leads rename column assigned_user_id to assigned_to_user_id;
alter table leads rename column description to problem_description;
alter table leads rename column closed_at to completed_at;

alter table leads add column customer_name varchar(120);
alter table leads add column customer_phone varchar(30);
alter table leads add column device_type varchar(80);
alter table leads add column device_model varchar(120);
alter table leads add column source varchar(80);
alter table leads add column cancelled_at timestamptz;

update leads
set customer_name = title,
    customer_phone = 'unknown',
    device_type = 'unknown',
    problem_description = coalesce(problem_description, 'No description provided'),
    status = case
        when status = 'WAITING_FOR_CLIENT' then 'WAITING_PARTS'
        else status
    end;

alter table leads alter column customer_name set not null;
alter table leads alter column customer_phone set not null;
alter table leads alter column device_type set not null;
alter table leads alter column problem_description set not null;

alter table leads drop column title;
alter table leads drop column priority;
alter table leads drop column due_date;

alter table leads add constraint ck_leads_status check (status in ('NEW', 'IN_PROGRESS', 'WAITING_PARTS', 'READY', 'COMPLETED', 'CANCELLED'));
alter table leads add constraint ck_leads_estimated_price_non_negative check (estimated_price is null or estimated_price >= 0);
alter table leads add constraint ck_leads_final_price_non_negative check (final_price is null or final_price >= 0);

create index if not exists idx_leads_client_id on leads(client_id);
create index if not exists idx_leads_assigned_to_user_id on leads(assigned_to_user_id);
create index if not exists idx_leads_status on leads(status);
create index if not exists idx_leads_source on leads(source);
create index if not exists idx_leads_created_at on leads(created_at);
create index if not exists idx_leads_company_status_created_at on leads(company_id, status, created_at);
create index if not exists idx_leads_company_lower_customer_name on leads(company_id, lower(customer_name));
create index if not exists idx_leads_customer_phone on leads(customer_phone);
