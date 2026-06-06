create table lead_assignees (
    id bigserial primary key,
    lead_id bigint not null references leads(id) on delete cascade,
    user_id bigint not null references users(id),
    company_id bigint not null references companies(id),
    assigned_at timestamptz not null default now(),
    assigned_by_user_id bigint not null references users(id),
    constraint uk_lead_assignee_user unique (lead_id, user_id)
);

create index idx_lead_assignees_company_user on lead_assignees (company_id, user_id);
create index idx_lead_assignees_lead on lead_assignees (lead_id);

insert into lead_assignees (lead_id, user_id, company_id, assigned_at, assigned_by_user_id)
select lead.id, lead.assigned_to_user_id, lead.company_id, coalesce(lead.updated_at, lead.created_at, now()), lead.assigned_to_user_id
from leads lead
where lead.assigned_to_user_id is not null
on conflict (lead_id, user_id) do nothing;

create table reminder_assignees (
    id bigserial primary key,
    reminder_id bigint not null references reminders(id) on delete cascade,
    user_id bigint not null references users(id),
    company_id bigint not null references companies(id),
    assigned_at timestamptz not null default now(),
    assigned_by_user_id bigint not null references users(id),
    constraint uk_reminder_assignee_user unique (reminder_id, user_id)
);

create index idx_reminder_assignees_company_user on reminder_assignees (company_id, user_id);
create index idx_reminder_assignees_reminder on reminder_assignees (reminder_id);

insert into reminder_assignees (reminder_id, user_id, company_id, assigned_at, assigned_by_user_id)
select reminder.id, reminder.assigned_to_user_id, reminder.company_id, coalesce(reminder.updated_at, reminder.created_at, now()), reminder.assigned_to_user_id
from reminders reminder
where reminder.assigned_to_user_id is not null
on conflict (reminder_id, user_id) do nothing;
