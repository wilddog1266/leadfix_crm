alter table clients rename column comment to notes;

alter table clients alter column full_name type varchar(120);
alter table clients alter column phone type varchar(30);
alter table clients alter column source type varchar(80);
alter table clients alter column notes type varchar(2000);

create index if not exists idx_clients_phone on clients(phone);
create index if not exists idx_clients_company_created_at on clients(company_id, created_at);
create index if not exists idx_clients_company_lower_full_name on clients(company_id, lower(full_name));
