# Interview Visitor Management – Backend

Spring Boot 4.2 · Java 25 · PostgreSQL · Flyway · JWT (Spring Security resource server)

Three departments use it:

| Role | Can do |
|---|---|
| `TA` | Candidates, job roles (and their allotted time), scheduling / rescheduling / cancelling interviews, staff accounts, dashboard |
| `RECEPTION` | Look up interview ID, check-in with photo, set/correct check-in & check-out times, extend time, live board |
| `INTERVIEWER` | Own interviews, overrun alerts (in-app + email), acknowledge, extend time |
| Candidate (no login) | Personal link from the invite email, or lookup by Interview ID + email |

## 1. Run it

```powershell
# one time: create the database (PostgreSQL 17 runs on port 5432 on this machine)
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -h localhost -p 5432 -c "CREATE DATABASE visitor_db;"

# start the API on http://localhost:8080
$env:DB_PASSWORD = "<your postgres password>"
.\mvnw.cmd spring-boot:run
```

Flyway creates all tables on first start. Starter accounts are created when the users table is empty
(password `Password@123`, change them after the first login):

- `ta@company.com` (TA)
- `reception@company.com` (Reception)
- `interviewer@company.com` (Interviewer)

Run the automated tests (in-memory H2, no PostgreSQL needed): `.\mvnw.cmd test`

### Configuration (environment variables)

| Variable | Default | Purpose |
|---|---|---|
| `DB_HOST` / `DB_PORT` / `DB_NAME` | localhost / 5432 / visitor_db | Database |
| `DB_USERNAME` / `DB_PASSWORD` | postgres / postgres | Database credentials |
| `JWT_SECRET` | dev value | **Set a random 32+ character value in production** |
| `APP_TIMEZONE` | Asia/Kolkata | Office time zone ("today", email times) |
| `FRONTEND_URL` | http://localhost:4200 | Used for the candidate link in emails |
| `CORS_ORIGINS` | http://localhost:4200 | Allowed browser origins |
| `PHOTO_DIR` | ./uploads/photos | Where candidate photos are stored |
| `MAIL_ENABLED` | false | `false` = emails are only written to the log |
| `MAIL_HOST` / `MAIL_PORT` / `MAIL_USERNAME` / `MAIL_PASSWORD` / `MAIL_SMTP_AUTH` / `MAIL_STARTTLS` / `MAIL_FROM` | – | SMTP settings (e.g. Office 365: smtp.office365.com, 587, auth+starttls true) |

Overrun timing (application.properties): monitor runs every 30 s, reminders every 10 minutes,
TA is alerted in-app from the 3rd alert.

## 2. Database

| Table | What it holds |
|---|---|
| `users` | Staff: name, email (login), BCrypt password, role `TA`/`RECEPTION`/`INTERVIEWER`, active |
| `job_roles` | Position title, department, **`slot_minutes` – allotted interview time per candidate** |
| `candidates` | Name, email, phone, resume link, notes |
| `interviews` | `interview_code` (INT-2026-00042), candidate, job role, interviewer, scheduled start/end (end = start + slot), location, status, candidate access token |
| `visits` | One per interview: photo, consent, ID proof, **check-in time, allotted minutes, extended minutes, expected check-out, check-out time**, overdue info, who checked in/out |
| `notifications` | In-app alerts (OVERDUE / REMINDER / INFO) per user |
| `audit_log` | Who did what (check-in, time edits, cancellations...) |

Interview status flow: `SCHEDULED → CHECKED_IN → (OVERDUE) → COMPLETED`, or `CANCELLED` / `NO_SHOW`.

## 3. API

All `/api/**` endpoints except `/api/auth/login` and `/api/public/**` need `Authorization: Bearer <token>`.
Errors are returned as `{status, title, detail, errors?}`. Times are ISO-8601 (`2026-11-25T10:30:00Z` or with offset).

### Auth
| Method | Path | Who | Notes |
|---|---|---|---|
| POST | `/api/auth/login` | anyone | `{email, password}` → `{token, expiresAt, user}` |
| GET | `/api/auth/me` | logged in | current user |
| POST | `/api/auth/change-password` | logged in | `{currentPassword, newPassword}` |

### Staff accounts (TA)
| GET `/api/users?role=` · POST `/api/users` `{fullName,email,role,phone,password}` · PUT `/api/users/{id}` `{fullName,email,role,phone,active}` · PUT `/api/users/{id}/password` `{newPassword}` |
|---|

### Job roles & allotted time
| Method | Path | Who |
|---|---|---|
| GET | `/api/job-roles?activeOnly=` | all |
| POST / PUT | `/api/job-roles`, `/api/job-roles/{id}` `{title, department, slotMinutes (5–480), description, active}` | TA |

### Candidates (TA)
GET `/api/candidates?q=` · GET/PUT `/api/candidates/{id}` · POST `/api/candidates` `{fullName, email, phone, resumeUrl, notes}` · GET `/api/candidates/{id}/interviews`

### Interviews
| Method | Path | Who | Notes |
|---|---|---|---|
| GET | `/api/interviews?from=&to=&status=&interviewerId=&q=` | all | dates default to today; `q` searches all dates; interviewers only get their own |
| GET | `/api/interviews/summary?date=` | TA, Reception | dashboard counts |
| GET | `/api/interviews/{id}` · `/api/interviews/code/{code}` | all | reception looks up the ID shown/scanned |
| POST | `/api/interviews` | TA | `{candidateId, jobRoleId, interviewerId, scheduledStart, location, notes, sendInvite}` – generates code, emails candidate (QR) + interviewer, rejects overlapping slots |
| PUT | `/api/interviews/{id}/reschedule` | TA | `{scheduledStart, interviewerId?, location?, notes?}` |
| POST | `/api/interviews/{id}/cancel` | TA | `{reason}` |
| POST | `/api/interviews/{id}/no-show` | TA, Reception | |
| POST | `/api/interviews/{id}/resend-invite` | TA | |

### Visits (reception desk)
| Method | Path | Who | Notes |
|---|---|---|---|
| POST | `/api/visits/check-in` | Reception | **multipart**: `photo` (jpeg/png/webp ≤5 MB), `interviewCode`, `photoConsent`, `idProofType?`, `idProofNumber?`, `checkInTime?` (default now), `allottedMinutes?` (default role slot), `remarks?`. Interview must be scheduled for today. |
| POST | `/api/visits/{id}/check-out` | Reception | `{checkOutTime?, remarks?}` (default now) |
| PUT | `/api/visits/{id}/times` | Reception | `{checkInTime?, checkOutTime?, allottedMinutes?, remarks?}` – manual corrections (audited) |
| POST | `/api/visits/{id}/extend` | Reception, assigned interviewer | `{minutes (5–120)}` |
| POST | `/api/visits/{id}/acknowledge` | assigned interviewer | "I'll send the candidate out" – resets reminder timer |
| GET | `/api/visits/active` | TA, Reception | everyone inside now, soonest due first |
| GET | `/api/visits?from=&to=` | TA, Reception | visit log by check-in date |
| GET | `/api/visits/{id}` · `/api/visits/{id}/photo` | TA, Reception, assigned interviewer | |

### Notifications (own)
GET `/api/notifications?unreadOnly=&limit=` → `{unreadCount, items}` · POST `/api/notifications/{id}/read` · POST `/api/notifications/read-all`

### Candidate access (public, no login)
| GET `/api/public/interviews/{token}` · POST `/api/public/interviews/lookup` `{code, email}` · GET `/api/public/interviews/{token}/qr` (PNG) |
|---|

## 4. Overrun handling

`OverdueMonitor` runs every 30 seconds:
1. An open visit whose `expected_check_out_time` has passed → interview becomes `OVERDUE`;
   the interviewer gets an in-app alert **and an email**; reception gets an in-app alert.
2. While still not checked out → the interviewer is reminded (in-app + email) every 10 minutes.
   On the 3rd alert the TA team is notified in-app.
3. Extending time or the interviewer acknowledging pauses the reminders; check-out ends them and records
   `exceeded_allotted_time`.
