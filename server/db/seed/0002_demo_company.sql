-- Demo data: one company, its Head Office and two invite codes, valid for 30 days.
-- Run once. The result shows the two codes in plain text; save them, because only
-- their hashes are stored and they can't be shown again.
--   owner    : one use, for you (the company owner)
--   employee : up to 50 uses, for testers
with org as (
  insert into app.organizations (name)
  values ('Isotop Software (demo)')
  returning id
),
office as (
  insert into app.offices (org_id, name, latitude, longitude)
  select id, 'Head Office', 3.1299, 101.6271 from org
  returning org_id
),
codes as (
  select 'owner'::app.member_role as role, upper(encode(extensions.gen_random_bytes(5), 'hex')) as code
  union all
  select 'employee'::app.member_role, upper(encode(extensions.gen_random_bytes(5), 'hex'))
),
saved as (
  insert into app.invites (org_id, code_hash, role, max_uses, expires_at)
  select org.id,
         encode(extensions.digest(codes.code, 'sha256'), 'hex'),
         codes.role,
         case when codes.role = 'owner' then 1 else 50 end,
         now() + interval '30 days'
  from org, codes
  returning role
)
select codes.role, codes.code from codes order by codes.role;
