# Patient app

A web application to list, search, create, update and delete patients.

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot, Spring Data JPA, REST, Gradle |
| Database | PostgreSQL, with Flyway for schema changes |
| Frontend | Angular, Angular Material |

## Run it

With Docker:

```sh
docker compose up --build
```

Then open http://localhost:4200. The database starts with 45 invented patients.

For development, run each part separately. You need Java 21, Node 24 and Docker. Start each command from this folder; the backend and frontend each need their own terminal.

```sh
docker compose up -d db
(cd backend && ./gradlew bootRun)
(cd frontend && npm ci && npm start)
```

The database starts empty this way. To add the invented patients, start the backend with the `demo` profile:

```sh
(cd backend && SPRING_PROFILES_ACTIVE=demo ./gradlew bootRun)
```

## Test it

```sh
(cd backend && ./gradlew test)
(cd frontend && npm ci && npm test -- --watch=false)
```

| Tests | What they cover |
|---|---|
| `PidTest` | Patient numbers and their check digit |
| `PatientServiceTest` | Service rules, with a mocked repository |
| `PatientControllerTest` | REST API: status codes, validation and paging, with a mocked service |
| `PatientIntegrationTest` | Search, paging and simultaneous edits on a real PostgreSQL (needs Docker) |
| `*.spec.ts` | Patient list and form |

## API

| Method | Path | Result |
|---|---|---|
| `GET` | `/api/patients?search=&page=0&size=10&sort=lastName,asc` | One page of patients |
| `GET` | `/api/patients/{id}` | One patient |
| `POST` | `/api/patients` | 201 and the new patient |
| `PUT` | `/api/patients/{id}` | The updated patient |
| `DELETE` | `/api/patients/{id}` | 204 |

Errors use the standard problem details format (RFC 9457). Invalid input returns 400 with a message for each field, an unknown patient returns 404, and an edit based on old data returns 409.

## Design decisions

- **Two IDs, two jobs:** `id` is a UUID used by the database and the API. `pid` is the patient number that people read, say and type.
- **PID:** created by the server and never edited, such as `P00000018`: a `P`, a 7-digit sequence number and a check digit (Luhn). Getting one digit wrong never gives another patient's PID. The `P` stops spreadsheets from dropping the leading zeros.
- **Search:** one box matches any part of the PID or name, in either order ("jane doe" or "Doe, Jane"), ignoring case.
- **Paging:** done by the database. The PID is always the last sort field, so patients with equal names keep a fixed order and none is repeated or skipped between pages. The page size is limited to 100.
- **Simultaneous edits:** each patient has a version number. If two people edit the same patient, the second save is rejected instead of silently overwriting the first.
- **Validation:** checked in the form for quick feedback, and again by the server, which has the final say.
- **Phone:** Australian mobile and landline numbers. Different ways of writing a number are stored in one format.
- **Postcode:** stored as text, because Northern Territory postcodes start with 0.
- **Demo data:** kept apart from the schema changes and loaded only with the `demo` profile, so invented patients never reach a real database by accident.

## Known limits

- There is no login, access control or audit log. A real health system needs all three.
- Delete is permanent. A real health system would usually archive the record instead.
- The postcode is not checked against the state or suburb.
- Overseas, 13 and 1800 phone numbers are not accepted.
- The API can sort by several fields, but the page always sorts by name.
- Search matches text anywhere in a name, so it reads the whole table. For a large number of patients, PostgreSQL's `pg_trgm` index would help.
