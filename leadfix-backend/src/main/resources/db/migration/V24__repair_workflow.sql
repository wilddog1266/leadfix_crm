-- Phase 1: Expand Lead with repair-specific fields and new statuses

alter table leads add column diagnosis varchar(2000);
alter table leads add column work_performed varchar(2000);
alter table leads add column technician_notes varchar(2000);

alter table leads drop constraint if exists ck_leads_status;
alter table leads add constraint ck_leads_status check (status in (
    'NEW', 'RECEIVED', 'DIAGNOSIS',
    'IN_PROGRESS', 'WAITING_PARTS',
    'READY', 'COMPLETED', 'CANCELLED'
));

-- Phase 2: RepairEvent timeline table

create table repair_events (
    id             bigserial    primary key,
    company_id     bigint       not null references companies(id),
    lead_id        bigint       not null references leads(id) on delete cascade,
    type           varchar(40)  not null,
    description    varchar(2000),
    actor_user_id  bigint       references users(id),
    created_at     timestamptz  not null default now()
);

create index idx_repair_events_lead on repair_events (lead_id);
create index idx_repair_events_company on repair_events (company_id);

alter table repair_events add constraint ck_repair_events_type check (type in (
    'DEVICE_RECEIVED', 'DIAGNOSIS_STARTED', 'DIAGNOSIS_COMPLETED',
    'WAITING_PARTS', 'REPAIR_STARTED', 'REPAIR_COMPLETED',
    'QUALITY_CHECK', 'READY_FOR_PICKUP',
    'CANCELLED', 'CUSTOM_NOTE'
));

-- Update activity type constraint for new REPAIR_EVENT_ADDED type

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
    'ATTACHMENT_DELETED',
    'DEVICE_CREATED',
    'DEVICE_UPDATED',
    'DEVICE_DELETED',
    'CLIENT_ARCHIVED',
    'CLIENT_RESTORED',
    'REPAIR_EVENT_ADDED'
));
