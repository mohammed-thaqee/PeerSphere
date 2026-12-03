# PeerSphere

Java 21, Spring Boot 4.2.0, Spring Cloud 2026.0.0, PostgreSQL.

| Service | Folder | Port | Database |
|---|---|---|---|
| Identity | identity-service | 8081 | identity_db |
| Learning | learning-service | 8082 | learning_db |
| Community | community-service | 8083 | community_db |
| Contribution | contribution-service | 8084 | contribution_db |

> **Status:** Identity, Learning and Community compile, pass their tests and run. The Contribution
> Service and the RabbitMQ publishing added to Learning and Community have not been compiled or tested yet.
> If a test fails, send the error output.

## Run locally (no Docker)
Needs JDK 21, Maven 3.9+ and PostgreSQL.

### 1. Download and unpack
Download `peersphere.zip`, extract it (`unzip peersphere.zip`, or Extract All on Windows)
into a new folder, and open a terminal in `peersphere`.

### 2. Test (no database needed)
    mvn -f identity-service/pom.xml test
    mvn -f learning-service/pom.xml test
    mvn -f community-service/pom.xml test
    mvn -f contribution-service/pom.xml test

### 3. Create the databases
In `psql -U postgres` (skip the identity lines if you already ran them):

    CREATE USER identity WITH PASSWORD 'change-me';
    CREATE DATABASE identity_db OWNER identity;
    CREATE USER learning WITH PASSWORD 'change-me';
    CREATE DATABASE learning_db OWNER learning;
    CREATE USER community WITH PASSWORD 'change-me';
    CREATE DATABASE community_db OWNER community;
    CREATE USER contribution WITH PASSWORD 'change-me';
    CREATE DATABASE contribution_db OWNER contribution;

### 4. Install RabbitMQ (for points)
See "RabbitMQ" at the end of this file. The services start without it, and events wait until it is available.

### 5. Start each service in its own terminal, Identity first
macOS/Linux:

    cd identity-service && DB_PASSWORD=change-me mvn spring-boot:run
    cd learning-service && DB_PASSWORD=change-me mvn spring-boot:run
    cd community-service && DB_PASSWORD=change-me mvn spring-boot:run
    cd contribution-service && DB_PASSWORD=change-me mvn spring-boot:run

Windows PowerShell:

    cd identity-service; $env:DB_PASSWORD="change-me"; mvn spring-boot:run
    cd learning-service; $env:DB_PASSWORD="change-me"; mvn spring-boot:run
    cd community-service; $env:DB_PASSWORD="change-me"; mvn spring-boot:run
    cd contribution-service; $env:DB_PASSWORD="change-me"; mvn spring-boot:run

To get an admin account (needed to approve alumni and add subjects), also set `ADMIN_EMAIL`
and `ADMIN_PASSWORD` (12+ characters) for the Identity Service. Students must use the
`college.edu` domain unless you set `STUDENT_EMAIL_DOMAIN`.

Check: http://localhost:8081/actuator/health and http://localhost:8082/actuator/health http://localhost:8083/actuator/health and http://localhost:8084/actuator/health

`docker-compose.yml` covers only the Identity Service for now.

## Identity Service API

| Method | Path | Access | Purpose |
|---|---|---|---|
| POST | /api/auth/register | public | Register as STUDENT or ALUMNI |
| POST | /api/auth/login | public | Get an access token |
| GET | /api/users/me | signed in | Own account and profile |
| PUT | /api/users/me/profile | signed in | Replace own profile |
| PUT | /api/users/me/password | signed in | Change password |
| GET | /api/users/{id} | signed in | Another member's profile |
| GET | /api/users/mentors?q=&department=&skill=&page= | signed in | Find members willing to mentor (skill must match exactly) |
| GET | /api/admin/users?status=PENDING_VERIFICATION | admin | List accounts (20 per page) |
| PUT | /api/admin/users/{id}/status | admin | Approve or suspend |
| PUT | /api/admin/users/{id}/roles | admin | Set roles |
| GET | /.well-known/jwks.json | public | Public key for token verification |
| GET | /actuator/health | public | Health check |

### Try it (macOS/Linux, or Git Bash)
    curl -i -X POST localhost:8081/api/auth/register -H 'Content-Type: application/json' \
      -d '{"email":"asha@college.edu","password":"password123","fullName":"Asha","accountType":"STUDENT"}'

    curl -i -X POST localhost:8081/api/auth/login -H 'Content-Type: application/json' \
      -d '{"email":"asha@college.edu","password":"password123"}'

    curl -i localhost:8081/api/users/me -H "Authorization: Bearer PASTE_ACCESS_TOKEN"

Change the email domain if you changed `STUDENT_EMAIL_DOMAIN`.

## How tokens work
- RS256 JWT, 60 minutes. Claims: `sub` (user ID), `email`, `roles`, `iss`, `iat`, `exp`, `jti`.
- Only this service signs. The gateway and other services will verify with the JWKS URL.
- Without key files, a new key pair is created at each start, so old tokens stop working.
  For fixed keys set `JWT_PRIVATE_KEY_PATH` and `JWT_PUBLIC_KEY_PATH` (mount them in Docker):

      openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out private.pem
      openssl pkey -in private.pem -pubout -out public.pem

## Known limits (to do)
- College email ownership is not verified (only the domain is checked). Needs an email OTP.
- No server-side logout or refresh tokens. Clients log out by discarding the token.
  Other services will accept an old token until it expires, even after suspension,
  demotion or a password change.
- Lockout (5 failures, 15 minutes) can be used to lock someone else out. Add rate limiting at the gateway.
- No password reset.
- `UserRegistered` event comes with RabbitMQ.
- Eureka client is included but off. Set `EUREKA_ENABLED=true` once the Eureka server exists.

## Learning Service API
All routes need `Authorization: Bearer <token>` from the Identity Service.

| Method | Path | Purpose |
|---|---|---|
| GET | /api/subjects | List subjects (6 are preloaded) |
| POST | /api/subjects | Add a subject (admin or coordinator) |
| POST | /api/questions | Ask a question |
| GET | /api/questions?q=&subjectId=&topic=&solved=&sort=&page= | Search; sort is RECENT, ACTIVE or POPULAR (most answers) |
| GET | /api/questions/{id} | Question with its answers |
| POST | /api/questions/{id}/answers | Answer |
| PUT / DELETE | /api/answers/{id}/vote | Add or remove your upvote |
| POST | /api/answers/{id}/accept | Accept an answer (asker only) |
| POST | /api/classes | Create a class |
| GET | /api/classes?subjectId=&status=&view=&page= | Browse; view is ALL, TEACHING or ENROLLED |
| GET | /api/classes/{id} | Class details |
| PUT / DELETE | /api/classes/{id}/enrollment | Enrol or withdraw |
| GET | /api/classes/{id}/enrollments | Roster (instructor or admin) |
| POST | /api/classes/{id}/complete | Mark completed (instructor) |
| POST | /api/classes/{id}/cancel | Cancel (instructor or admin) |

### Try it (macOS/Linux or Git Bash)
    curl localhost:8082/api/subjects -H "Authorization: Bearer $TOKEN"

    curl -X POST localhost:8082/api/questions -H "Authorization: Bearer $TOKEN" \
      -H 'Content-Type: application/json' \
      -d '{"subjectId":"00000000-0000-0000-0000-000000000001","title":"What is a heap?","body":"Please explain."}'

### Rules
- You cannot upvote or accept your own answer. An accepted answer cannot be changed.
- Meeting links (https) are shown only to the instructor and enrolled students.
- Enrolment closes when the class starts.
- A class can be completed only after its scheduled end, with at least one student enrolled.
- Times are ISO 8601, for example `2026-12-10T17:00:00+05:30`.

### Events
`AnswerAccepted` and `ClassCompleted` are saved to the `outbox_events` table.
They are sent to RabbitMQ automatically (see the RabbitMQ section) and wait in the table while the broker is down.

### Known limits
- No editing or deleting of questions, answers or classes.
- Attachments are links only (no file upload).
- Responses contain user IDs; get names from `GET /api/users/{id}` on the Identity Service.
- A suspended user can keep using this service until their token expires (up to 60 minutes).

## Community Service API (port 8083)
All routes need `Authorization: Bearer <token>` from the Identity Service.

| Method | Path | Purpose |
|---|---|---|
| POST | /api/communities | Create a community (you become the owner) |
| GET | /api/communities?q=&category=&mine=&page= | Search communities |
| GET | /api/communities/{id} | Details, with your role if you are a member |
| PUT / DELETE | /api/communities/{id}/membership | Join or leave |
| GET | /api/communities/{id}/members | Member list (members only) |
| PUT | /api/communities/{id}/members/{userId}/role | Set MODERATOR or MEMBER (owner) |
| DELETE | /api/communities/{id}/members/{userId} | Remove a member (owner or moderator) |
| POST / GET | /api/communities/{id}/posts | Create or list posts (members only; `type=ANNOUNCEMENT` for staff) |
| GET / DELETE | /api/posts/{id} | Read a post with its comments, or delete it |
| POST | /api/posts/{id}/comments | Comment |
| DELETE | /api/comments/{id} | Delete a comment (author or staff) |
| POST / GET | /api/communities/{id}/events | Create (staff) or list events |
| GET | /api/events/{id} | Event details |
| PUT / DELETE | /api/events/{id}/rsvp | Register or unregister |
| POST | /api/events/{id}/complete | Mark completed (organizer) |
| POST | /api/events/{id}/cancel | Cancel (organizer or staff) |
| POST | /api/mentorship/requests | Ask a mentor (`mentorId`, `message`) |
| GET | /api/mentorship/requests?view=INCOMING\|OUTGOING&status= | Your requests |
| POST | /api/mentorship/requests/{id}/accept, /decline | Mentor responds |
| POST | /api/mentorship/requests/{id}/cancel | Mentee cancels while pending |
| POST | /api/mentorship/requests/{id}/complete | Mentee confirms it happened |

### Typical flow
1. A mentor sets `willingToMentor: true` and some skills with `PUT /api/users/me/profile` (port 8081).
2. A student finds them with `GET /api/users/mentors?skill=Java` (port 8081).
3. The student sends a request to the Community Service; the mentor accepts; after the sessions
   the student confirms completion.

### Rules
- Posts, comments, events and the member list are visible only to community members.
- The owner cannot leave. Ownership cannot be transferred yet.
- The mentor earns the `MentorshipCompleted` event only when the **mentee** confirms.
- An event can be completed only by its organizer, after its scheduled end, with at least one RSVP.
- The mentorship request checks the mentor with the Identity Service, so Identity must be running.

### Events
`MentorshipCompleted` and `CommunityEventCompleted` are saved to `outbox_events`.
They are sent to RabbitMQ automatically (see the RabbitMQ section) and wait in the table while the broker is down.

### Known limits
- Alumni can join communities, but there is no alumni-specific directory yet beyond mentor search.
- A suspended user can keep using this service until their token expires.
- Community points can still be farmed with fake accounts (organizer plus one RSVP); the Contribution Service needs caps.
- No community editing or deletion.

## RabbitMQ (no Docker)
Learning and Community save events (`AnswerAccepted`, `ClassCompleted`, `MentorshipCompleted`,
`CommunityEventCompleted`) in their own database and send them to RabbitMQ every 2 seconds.
The Contribution Service reads them and awards points.

### Install on Windows
1. Install Erlang/OTP (64-bit) first, as administrator. See the [RabbitMQ Windows guide](https://www.rabbitmq.com/docs/install-windows) for the supported version.
2. Install RabbitMQ Server with its installer, as administrator. It starts as a Windows service on port 5672.
3. The user `guest` / password `guest` works from the same computer, which is what the services use.
4. Check: Start menu, "RabbitMQ Command Prompt", then `rabbitmqctl.bat status`.
5. Optional web page: in that prompt run `rabbitmq-plugins.bat enable rabbitmq_management`, then open http://localhost:15672 (guest / guest). Under Queues you will see `contribution.events` and the dead-letter queue `contribution.events.dlq`.

To use another broker, set `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME` and `RABBITMQ_PASSWORD`.

### Try the whole chain
1. Register users A and B (Identity, 8081). Use A's token to ask a question and B's token to answer it (Learning, 8082).
2. As A, `POST /api/answers/{answerId}/accept`.
3. Within a few seconds, as B: `GET http://localhost:8084/api/contributions/me` shows 10 points, and B appears on `GET /api/leaderboard`.

### If something goes wrong
- **No points:** check the queue in the web page. Events stay in the `outbox_events` table of the sending service until RabbitMQ confirms them, so nothing is lost while the broker is down.
- **A message that cannot be processed** (it fails 3 attempts) goes to `contribution.events.dlq`, where you can read it in the web page.

## Contribution Service API (port 8084)
All routes need `Authorization: Bearer <token>` from the Identity Service.

| Method | Path | Access | Purpose |
|---|---|---|---|
| GET | /api/contributions/me | signed in | Points, rank, counts, badges |
| GET | /api/contributions/users/{id} | signed in | Another member's contribution profile |
| GET | /api/contributions/me/history?page= | signed in | Every point transaction |
| GET | /api/leaderboard?page= | signed in | Ranking (equal points share a rank) |
| GET | /api/admin/point-rules | admin | Current rules |
| PUT | /api/admin/point-rules/{eventType} | admin | Change points and daily limit |
| POST | /api/volunteering/opportunities | coordinator, admin | Publish an opportunity |
| GET | /api/volunteering/opportunities?status=&page= | signed in | Browse |
| GET | /api/volunteering/opportunities/{id} | signed in | Details and your registration |
| POST | /api/volunteering/opportunities/{id}/cancel | its coordinator, admin | Stop sign-ups |
| PUT / DELETE | /api/volunteering/opportunities/{id}/registration | signed in | Register, or withdraw before it starts |
| POST | /api/volunteering/opportunities/{id}/registration/submit | signed in | Submit your hours: `{"minutes": 90, "note": "..."}` |
| GET | /api/volunteering/registrations/mine | signed in | Your registrations |
| GET | /api/volunteering/opportunities/{id}/registrations?status= | its coordinator, admin | Who signed up |
| POST | /api/volunteering/registrations/{id}/approve | its coordinator, admin | Approve, optionally `{"approvedMinutes": 60}` |
| POST | /api/volunteering/registrations/{id}/reject | its coordinator, admin | Reject with `{"comment": "..."}`; the student can resubmit |

### Point rules (changeable by an admin)
| Activity | Points | Limit per user per day (UTC) |
|---|---|---|
| Answer accepted | 10 | 10 awards |
| Class completed (instructor) | 20 | 3 |
| Mentorship completed (mentor) | 15 | 5 |
| Community event completed (organizer) | 25 | 2 |
| Approved volunteering | 5 per verified hour (rounded down) | none |

Activity past a limit is recorded with 0 points, so a burst of activity cannot inflate a score.
Posting an answer earns nothing by itself: points come only after the asker accepts it.
Every activity can be rewarded once, even if its message is delivered twice.

### Badges
First accepted answer, 10 accepted answers, first class, 5 classes, first mentorship, 5 mentorships,
first community event, 10 verified volunteering hours, 100 points, 500 points.

### Rules
- Nobody can approve their own volunteering hours. Only the coordinator who published an opportunity (or an admin) can approve or reject its hours.
- Hours can be submitted only after the opportunity starts, and cannot exceed its length. The approver may approve fewer minutes than claimed.
- Coordinator and admin roles are granted by an admin in the Identity Service (`PUT /api/admin/users/{id}/roles`).

### Known limits
- The leaderboard shows user IDs. Get names from `GET /api/users/{id}` on the Identity Service.
- Roles come from the token, so a role change applies at the next login.
- Fake accounts can still earn points from each other within the daily limits.
- No volunteering approval limit per day, and no editing of opportunities.

## API Gateway (port 8080)
One address for the frontend. It only forwards requests; each service still checks the JWT itself.

| Path prefix | Goes to |
|---|---|
| `/api/auth`, `/api/users`, `/api/admin/users`, `/.well-known` | Identity (8081) |
| `/api/subjects`, `/api/classes`, `/api/questions`, `/api/answers` | Learning (8082) |
| `/api/communities`, `/api/mentorship`, `/api/posts`, `/api/comments`, `/api/events` | Community (8083) |
| `/api/contributions`, `/api/leaderboard`, `/api/admin/point-rules`, `/api/volunteering` | Contribution (8084) |

Run `api-gateway` (`ApiGatewayApplication`) after the four services. Check: http://localhost:8080/actuator/health.
The browser origins allowed by CORS are set with `CORS_ALLOWED_ORIGINS` (default: ports 5173 and 3000 on localhost).
Service addresses can be changed with `IDENTITY_URL`, `LEARNING_URL`, `COMMUNITY_URL` and `CONTRIBUTION_URL`.

## Discovery Server (optional, port 8761)
A Eureka registry. The services are set to not register (`EUREKA_ENABLED=false`), so you do not need it
locally; the gateway uses the fixed addresses above. Run `DiscoveryServerApplication` and set
`EUREKA_ENABLED=true` on the services only if you want to show service discovery in the project demo.

## Frontend (React, port 5173)
Needs Node.js 20 or newer (`node --version`). It talks only to the API Gateway on port 8080.

1. Start RabbitMQ, the four services and the API Gateway.
2. In a terminal, from the `frontend` folder: `npm install`, then `npm run dev`.
3. Open http://localhost:5173.

To point the app at another gateway address, copy `.env.example` to `.env` and change `VITE_API_URL`.
The gateway's `CORS_ALLOWED_ORIGINS` must include the address the frontend runs on (default: ports 5173 and 3000).

Pages: sign in and register, home (points ring, badges, recent points), questions with answers, votes and accept,
classes, communities (posts, events, members), mentorship (find a mentor, incoming and sent requests),
volunteering (sign up, submit hours, coordinator review), leaderboard, my profile, member profiles, and admin
(approve accounts, change roles, point rules, subjects).
