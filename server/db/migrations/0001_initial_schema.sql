-- GPS Attendance: companies, offices, members, invite codes and devices.
--
-- Everything lives in its own "app" schema. Supabase's public Data API doesn't expose it:
-- only the GPS Attendance API reads and writes it, over a direct Postgres connection.
-- Passwords and sign-in are handled by Supabase Auth (auth.users); these tables only
-- reference users by id.

create schema if not exists app;
revoke all on schema app from public, anon, authenticated;

create type app.member_role as enum ('owner', 'admin', 'employee');
create type app.member_status as enum ('active', 'disabled');
create type app.device_platform as enum ('android', 'ios');

-- A company that uses the app. The employer is the customer.
create table app.organizations (
  id         uuid primary key default gen_random_uuid(),
  name       text not null check (length(trim(name)) between 1 and 120),
  created_at timestamptz not null default now()
);

-- Where employees check in. Radius and opening hours come from here, not from the app.
create table app.offices (
  id               uuid primary key default gen_random_uuid(),
  org_id           uuid not null references app.organizations (id) on delete cascade,
  name             text not null check (length(trim(name)) between 1 and 120),
  latitude         double precision not null check (latitude between -90 and 90),
  longitude        double precision not null check (longitude between -180 and 180),
  radius_m         integer not null default 100 check (radius_m between 25 and 2000),
  opens_at_minute  smallint not null default 540 check (opens_at_minute between 0 and 1439),
  closes_at_minute smallint not null default 1080 check (closes_at_minute between 1 and 1440),
  time_zone        text not null default 'Asia/Kuala_Lumpur',
  created_at       timestamptz not null default now(),
  check (closes_at_minute > opens_at_minute)
);
create index offices_org_idx on app.offices (org_id);

-- What the app shows about a person. Email and password stay in auth.users.
create table app.profiles (
  user_id    uuid primary key references auth.users (id) on delete cascade,
  full_name  text not null check (length(trim(full_name)) between 1 and 120),
  created_at timestamptz not null default now()
);

-- An invite or join code. Only the SHA-256 hash of the code is stored (uppercase, no spaces),
-- so a database leak doesn't hand out usable codes.
create table app.invites (
  id          uuid primary key default gen_random_uuid(),
  org_id      uuid not null references app.organizations (id) on delete cascade,
  code_hash   text not null unique,
  email       text, -- when set, only this address can use the code
  role        app.member_role not null default 'employee',
  max_uses    integer not null default 1 check (max_uses >= 1),
  used_count  integer not null default 0 check (used_count >= 0),
  expires_at  timestamptz not null,
  revoked_at  timestamptz,
  created_by  uuid references auth.users (id) on delete set null,
  created_at  timestamptz not null default now(),
  check (used_count <= max_uses),
  check (email is null or email = lower(email))
);
create index invites_org_idx on app.invites (org_id);

-- Who belongs to which company, with which role. Registration with an invite creates one.
create table app.memberships (
  org_id    uuid not null references app.organizations (id) on delete cascade,
  user_id   uuid not null references auth.users (id) on delete cascade,
  role      app.member_role not null default 'employee',
  status    app.member_status not null default 'active',
  invite_id uuid references app.invites (id) on delete set null,
  joined_at timestamptz not null default now(),
  primary key (org_id, user_id)
);
create index memberships_user_idx on app.memberships (user_id);

-- Phones an employee signs in from (one device per account comes later, as an org rule).
create table app.devices (
  id              uuid primary key default gen_random_uuid(),
  user_id         uuid not null references auth.users (id) on delete cascade,
  installation_id text not null check (length(installation_id) between 8 and 128),
  platform        app.device_platform not null,
  model           text,
  created_at      timestamptz not null default now(),
  last_seen_at    timestamptz not null default now(),
  revoked_at      timestamptz,
  unique (user_id, installation_id)
);

-- Defence in depth: row-level security on, with no policies. If this schema were ever exposed
-- by mistake, the public "anon" and "authenticated" roles still couldn't read or write a row.
-- The API connects as the tables' owner, which isn't limited by these rules.
alter table app.organizations enable row level security;
alter table app.offices       enable row level security;
alter table app.profiles      enable row level security;
alter table app.invites       enable row level security;
alter table app.memberships   enable row level security;
alter table app.devices       enable row level security;
