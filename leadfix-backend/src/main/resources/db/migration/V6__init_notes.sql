create table notes (
    id bigserial primary key,
    company_id bigint not null references companies(id) on delete cascade,
    lead_id bigint not null references leads(id) on delete cascade,
    author_id bigint references users(id) on delete set null,
    text varchar(2000) not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index idx_notes_company_lead on notes(company_id, lead_id);
