create table app_user (
  id uuid primary key default gen_random_uuid(),
  phone text unique not null,
  name text not null,
  created_at timestamptz not null default now()
);

create table business (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  business_type text,
  created_at timestamptz not null default now()
);

create table business_member (
  business_id uuid not null references business,
  user_id uuid not null references app_user,
  role text not null check (role in ('OWNER','STAFF')),
  primary key (business_id, user_id)
);

create table party (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references business,
  name text not null,
  phone text,
  custom_attributes jsonb not null default '{}',
  unique (business_id, id)
);

create table party_alias (
  business_id uuid not null,
  party_id uuid not null,
  alias text not null,
  primary key (business_id, party_id, alias),
  foreign key (business_id, party_id) references party (business_id, id)
);

create table entry_type (
  code text primary key,
  balance_sign smallint not null check (balance_sign in (-1,0,1)),
  credit_sign smallint check (credit_sign in (-1,1)),
  needs_payment_mode boolean not null,
  needs_party boolean not null
);

insert into entry_type values
  ('PURCHASE',            0,   -1, true,  false),
  ('SALE',                0,    1, true,  false),
  ('PAYMENT_OUT',         1, null, true,  true),
  ('PAYMENT_IN',         -1, null, true,  true),
  ('EXPENSE',             0, null, true,  false),
  ('OPENING_RECEIVABLE',  1, null, false, true),
  ('OPENING_PAYABLE',    -1, null, false, true);

create table ledger_entry (
  id uuid primary key default gen_random_uuid(),
  business_id uuid not null references business,
  party_id uuid,
  entry_type text not null references entry_type,
  payment_mode text check (payment_mode in ('CASH','UPI','BANK','CREDIT')),
  amount numeric(14,2) not null check (amount > 0),
  currency char(3) not null default 'INR',
  entry_date date not null,
  description text,
  custom_attributes jsonb not null default '{}',
  status text not null default 'ACTIVE' check (status in ('ACTIVE','VOIDED')),
  replaces_id uuid,
  idempotency_key uuid not null,
  created_by uuid not null references app_user,
  created_at timestamptz not null default now(),
  unique (business_id, id),
  unique (business_id, idempotency_key),
  foreign key (business_id, party_id) references party (business_id, id),
  foreign key (business_id, replaces_id)
    references ledger_entry (business_id, id)
);

create index on ledger_entry (business_id, entry_date);
create index on ledger_entry (business_id, party_id, entry_date);

create table audit_event (
  id bigint generated always as identity primary key,
  business_id uuid not null references business,
  entity_type text not null,
  entity_id uuid not null,
  action text not null,
  old_values jsonb,
  new_values jsonb,
  performed_by uuid not null references app_user,
  performed_at timestamptz not null default now()
);