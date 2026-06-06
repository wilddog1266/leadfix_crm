alter table users
    add column telegram_user_id bigint,
    add column telegram_username varchar(255),
    add column telegram_first_name varchar(255),
    add column telegram_last_name varchar(255),
    add column telegram_photo_url varchar(1024),
    add column telegram_linked_at timestamptz;

alter table users
    add constraint uq_users_telegram_user_id unique (telegram_user_id);
