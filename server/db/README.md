# Database

Postgres on Supabase (Singapore). Run the files in `migrations/` in order, once each, in the
Supabase dashboard's SQL Editor. `seed/` holds optional demo data.

| File | What it does |
|---|---|
| `migrations/0001_initial_schema.sql` | Companies, offices, profiles, invite codes, memberships and devices, in a private `app` schema |
| `seed/0002_demo_company.sql` | A demo company, its Head Office and two invite codes (shown once) |

Invite codes are stored only as SHA-256 hashes of the uppercase code without spaces. The API
hashes what the user types the same way before looking it up.
