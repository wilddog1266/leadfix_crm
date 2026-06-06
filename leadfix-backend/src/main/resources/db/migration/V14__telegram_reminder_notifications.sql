alter table reminders add column notification_sent_at timestamp with time zone;
alter table reminders add column notification_error varchar(500);
alter table reminders add column notification_attempts integer not null default 0;

create index if not exists idx_reminders_notification_due
    on reminders(status, due_at, notification_sent_at);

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
    'REMINDER_NOTIFICATION_FAILED'
));
