alter table notes rename to lead_notes;
alter table lead_notes rename column author_id to author_user_id;
alter table lead_notes rename column text to content;

create index if not exists idx_lead_notes_company_id on lead_notes(company_id);
create index if not exists idx_lead_notes_lead_id on lead_notes(lead_id);
create index if not exists idx_lead_notes_author_user_id on lead_notes(author_user_id);
create index if not exists idx_lead_notes_created_at on lead_notes(created_at);
create index if not exists idx_lead_notes_company_lead_created_at on lead_notes(company_id, lead_id, created_at);

alter table activity_events rename to activities;
alter table activities rename column user_id to actor_user_id;
alter table activities rename column event_type to type;
alter table activities add column client_id bigint references clients(id) on delete cascade;
alter table activities alter column metadata_json type text using metadata_json::text;

alter table activities drop constraint if exists ck_activity_event_type;
update activities
set type = case
    when type = 'STATUS_CHANGED' then 'LEAD_STATUS_CHANGED'
    when type = 'NOTE_ADDED' then 'NOTE_CREATED'
    else type
end;
alter table activities add constraint ck_activities_type check (type in (
    'LEAD_CREATED',
    'LEAD_UPDATED',
    'LEAD_STATUS_CHANGED',
    'LEAD_DELETED',
    'NOTE_CREATED',
    'NOTE_UPDATED',
    'NOTE_DELETED',
    'CLIENT_CREATED',
    'CLIENT_UPDATED',
    'CLIENT_DELETED'
));

create index if not exists idx_activities_company_id on activities(company_id);
create index if not exists idx_activities_lead_id on activities(lead_id);
create index if not exists idx_activities_client_id on activities(client_id);
create index if not exists idx_activities_actor_user_id on activities(actor_user_id);
create index if not exists idx_activities_type on activities(type);
create index if not exists idx_activities_created_at on activities(created_at);
create index if not exists idx_activities_company_created_at on activities(company_id, created_at);
create index if not exists idx_activities_company_lead_created_at on activities(company_id, lead_id, created_at);
