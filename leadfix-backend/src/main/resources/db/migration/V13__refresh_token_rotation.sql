alter table refresh_tokens
    add column family_id uuid,
    add column replaced_by_token_hash varchar(64),
    add column revoked_reason varchar(80),
    add column last_used_at timestamptz;

update refresh_tokens
set family_id = (
    substr(md5(id::text || token_hash), 1, 8) || '-' ||
    substr(md5(id::text || token_hash), 9, 4) || '-' ||
    substr(md5(id::text || token_hash), 13, 4) || '-' ||
    substr(md5(id::text || token_hash), 17, 4) || '-' ||
    substr(md5(id::text || token_hash), 21, 12)
)::uuid
where family_id is null;

alter table refresh_tokens
    alter column family_id set not null;

create index idx_refresh_tokens_family_id on refresh_tokens(family_id);
create index idx_refresh_tokens_expires_revoked on refresh_tokens(expires_at, revoked_at);
