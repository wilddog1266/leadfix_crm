create table activity_events (
    id bigserial primary key,
    company_id bigint not null references companies(id) on delete cascade,
    lead_id bigint references leads(id) on delete cascade,
    user_id bigint references users(id) on delete set null,
    event_type varchar(40) not null,
    message varchar(500) not null,
    metadata_json jsonb,
    created_at timestamptz not null default now(),
    constraint ck_activity_event_type check (event_type in (
        'LEAD_CREATED',
        'LEAD_UPDATED',
        'STATUS_CHANGED',
        'NOTE_ADDED',
        'REMINDER_CREATED',
        'REMINDER_COMPLETED',
        'CLIENT_UPDATED',
        'ASSIGNEE_CHANGED'
    ))
);

create index idx_activity_events_company_lead_created_at on activity_events(company_id, lead_id, created_at);
