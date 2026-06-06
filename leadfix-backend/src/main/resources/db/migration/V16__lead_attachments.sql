create table lead_attachments (
    id bigserial primary key,
    company_id bigint not null references companies(id) on delete cascade,
    lead_id bigint not null references leads(id) on delete cascade,
    uploaded_by_user_id bigint not null references users(id) on delete restrict,
    original_file_name varchar(255) not null,
    stored_file_name varchar(120) not null,
    content_type varchar(120) not null,
    size_bytes bigint not null,
    storage_path varchar(500) not null,
    created_at timestamptz not null default now(),
    constraint ck_lead_attachments_size_positive check (size_bytes > 0)
);

create index idx_lead_attachments_company_id on lead_attachments(company_id);
create index idx_lead_attachments_lead_id on lead_attachments(lead_id);
create index idx_lead_attachments_uploaded_by_user_id on lead_attachments(uploaded_by_user_id);
create index idx_lead_attachments_created_at on lead_attachments(created_at);
create index idx_lead_attachments_company_lead_created_at on lead_attachments(company_id, lead_id, created_at);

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
    'REMINDER_DELETED',
    'REMINDER_NOTIFICATION_SENT',
    'REMINDER_NOTIFICATION_FAILED',
    'ATTACHMENT_UPLOADED',
    'ATTACHMENT_DELETED'
));
