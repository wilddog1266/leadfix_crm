alter table users
    add column telegram_chat_id bigint,
    add column telegram_invite_token varchar(128),
    add column telegram_invite_created_at timestamptz,
    add column telegram_invite_expires_at timestamptz;

alter table users
    add constraint uq_users_telegram_invite_token unique (telegram_invite_token);

create index idx_users_telegram_chat_id on users (telegram_chat_id);
