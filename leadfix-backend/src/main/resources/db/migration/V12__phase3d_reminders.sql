alter table reminders rename column assigned_user_id to assigned_to_user_id;
alter table reminders rename column remind_at to due_at;

alter table reminders alter column lead_id drop not null;
alter table reminders alter column title type varchar(160);
alter table reminders alter column description type varchar(2000);

alter table reminders add column client_id bigint references clients(id) on delete cascade;
alter table reminders add column status varchar(30);
alter table reminders add column created_by_user_id bigint references users(id) on delete set null;

update reminders
set status = case when completed then 'COMPLETED' else 'OPEN' end;

update reminders
set created_by_user_id = (
    select users.id
    from users
    where users.company_id = reminders.company_id
    order by users.id
    limit 1
)
where created_by_user_id is null;

alter table reminders alter column status set not null;
alter table reminders alter column created_by_user_id set not null;

alter table reminders add constraint ck_reminders_status check (status in ('OPEN', 'COMPLETED', 'CANCELLED'));
alter table reminders add constraint ck_reminders_target_required check (lead_id is not null or client_id is not null);

alter table reminders drop column completed;

create index if not exists idx_reminders_company_id on reminders(company_id);
create index if not exists idx_reminders_lead_id on reminders(lead_id);
create index if not exists idx_reminders_client_id on reminders(client_id);
create index if not exists idx_reminders_assigned_to_user_id on reminders(assigned_to_user_id);
create index if not exists idx_reminders_status on reminders(status);
create index if not exists idx_reminders_due_at on reminders(due_at);
create index if not exists idx_reminders_created_by_user_id on reminders(created_by_user_id);
create index if not exists idx_reminders_company_status_due_at on reminders(company_id, status, due_at);
create index if not exists idx_reminders_company_due_at on reminders(company_id, due_at);

alter table activities drop constraint if exists ck_activities_type;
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
    'CLIENT_DELETED',
    'REMINDER_CREATED',
    'REMINDER_UPDATED',
    'REMINDER_COMPLETED',
    'REMINDER_CANCELLED',
    'REMINDER_REOPENED',
    'REMINDER_DELETED'
));
