# GPS Attendance API

Ktor server for registration with invite codes and sign-in. Accounts and passwords live in
Supabase Auth; companies, offices, members and invites live in Supabase Postgres (`app` schema,
see `db/`). The app only talks to this API, never to Supabase directly.

## Endpoints

| Method | Path | Body | Success |
|---|---|---|---|
| GET | `/health` | | `200 {"status":"ok"}` |
| POST | `/v1/auth/register` | `{inviteCode, fullName, email, password}` | `201` session |
| POST | `/v1/auth/login` | `{email, password}` | `200` session |
| POST | `/v1/auth/refresh` | `{refreshToken}` | `200` session |
| POST | `/v1/auth/logout` | `Authorization: Bearer <accessToken>` | `204` |
| GET | `/v1/me` | `Authorization: Bearer <accessToken>` | `200` member |

A session is `{accessToken, refreshToken, expiresInSeconds, me}`, and `me` is
`{userId, email, fullName, organization: {id, name}, role}`. Errors are `{code, message}`;
the codes are in `core/api` (`ApiErrorCode`). Register, login and refresh are limited to
10 requests a minute per address.

## Settings (environment variables)

| Name | Where to find it |
|---|---|
| `SUPABASE_URL` | `https://<project id>.supabase.co` |
| `SUPABASE_PUBLISHABLE_KEY` | Supabase: Project Settings → API Keys → publishable key |
| `SUPABASE_SECRET_KEY` | Supabase: Project Settings → API Keys → secret key. Admin rights: server only, never in git or the app |
| `DATABASE_URL` | Supabase: Connect → Session pooler connection string, with the database password filled in (URL-encode special characters) |
| `PORT` | Optional, default 8080 (Render sets it) |
| `DATABASE_POOL_SIZE` | Optional, default 3 |

## Run on your Mac

```
export SUPABASE_URL=https://<project id>.supabase.co
export SUPABASE_PUBLISHABLE_KEY=...
export SUPABASE_SECRET_KEY=...
export DATABASE_URL='postgresql://postgres.<project id>:<password>@<host>:5432/postgres'
./gradlew :server:run
```

Then `curl localhost:8080/health`. Tests: `./gradlew :server:test :core:api:allTests`.

## Docker

```
docker build -f server/Dockerfile -t gps-attendance-api .
docker run --rm -p 8080:8080 -e SUPABASE_URL=... -e SUPABASE_PUBLISHABLE_KEY=... -e SUPABASE_SECRET_KEY=... -e DATABASE_URL=... gps-attendance-api
```
