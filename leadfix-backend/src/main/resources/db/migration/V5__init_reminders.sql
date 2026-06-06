create table reminders (
    id bigserial primary key,
    company_id bigint not null references companies(id) on delete cascade,
    lead_id bigint not null references leads(id) on delete cascade,
    assigned_user_id bigint references users(id) on delete set null,
    title varchar(150) not null,
    description varchar(1000),
    remind_at timestamptz not null,
    completed boolean not null default false,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    completed_at timestamptz
);

create index idx_reminders_company_remind_at on reminders(company_id, remind_at);
create index idx_reminders_company_completed on reminders(company_id, completed);
