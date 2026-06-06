alter table leads add column public_status_token varchar(64);

update leads
set public_status_token = md5(random()::text || clock_timestamp()::text || id::text)
where public_status_token is null;

alter table leads alter column public_status_token set not null;

alter table leads add constraint uq_leads_public_status_token unique (public_status_token);
