# Simplified Master Patient Index (MPI)

Hospitals send patient records. This project decides whether each record belongs to a known person or a new one.

| File | Contents |
|---|---|
| `README.md` | Data model, matching rules, samples |
| [`schema.sql`](schema.sql) | The data model as PostgreSQL tables |
| [`schema-check.sql`](schema-check.sql) | Checks that the constraints accept and reject the right rows |
| [`PatientMatcher.java`](PatientMatcher.java) | Matching algorithm and samples |
| [`PatientMatcherTest.java`](PatientMatcherTest.java) | JUnit tests |

Run the samples with Java 21 or later. No build is needed:

```
java PatientMatcher.java
```

Run the tests. They need only the standalone JUnit file, downloaded once:

```
curl -o junit.jar https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.11.4/junit-platform-console-standalone-1.11.4.jar
```

```
javac -cp junit.jar -d out *.java
java -jar junit.jar execute -cp out --scan-classpath
```

Check the schema against an empty, throwaway PostgreSQL database:

```
psql -f schema.sql -f schema-check.sql
```

The project assumes an Australian setting. All patient data here is invented, and the phone numbers are ones set aside for fictional use in Australia.

## 1. Data model

```mermaid
erDiagram
    source_system  ||--o{ patient_record     : sends
    person         ||--o{ patient_record     : "is described by"
    person         |o--o{ person             : "is merged into"
    patient_record ||--o{ patient_identifier : has
    patient_record ||--o{ match_decision     : "is evaluated in"
    person         |o--o{ match_decision     : "is candidate in"

    source_system {
        uuid id PK
        text code UK
        text name
    }
    person {
        uuid id PK "unique with status"
        uuid merged_into_id FK "null if PRIMARY"
        text status "PRIMARY or DUPLICATE, generated"
        text target_status "generated, for the FK only"
        timestamptz created_at
    }
    patient_record {
        uuid id PK
        uuid person_id FK
        uuid source_system_id FK "unique with mrn"
        text mrn "unique with source_system_id"
        text full_name
        text normalized_name
        date date_of_birth
        text sex
        text address
        timestamptz created_at
        timestamptz updated_at
    }
    patient_identifier {
        uuid id PK
        uuid patient_record_id FK
        text type "NATIONAL_ID, PHONE, EMAIL"
        text value
        text normalized_value
    }
    match_decision {
        uuid id PK
        uuid patient_record_id FK
        uuid candidate_person_id FK "null for NO_MATCH"
        text decision
        text[] matched_fields
        text review_outcome
        text reviewed_by
        timestamptz reviewed_at
        text review_note "optional"
        timestamptz created_at
    }
```

**`patient_record`** holds the latest demographics from one hospital and maps that hospital's MRN to a `person`. Each hospital's version is kept separate, so linking never blends or overwrites them. An update from the same hospital replaces its earlier version, and the backend sets `updated_at`.

**Linking.** Records are the same person when they share a `person_id`, or when their persons have been merged.

**Merging.** When two persons turn out to be the same, one becomes a `DUPLICATE` that points to the `PRIMARY` through `merged_into_id`. No records move. This has three benefits:

- A hospital that stored the old person ID can still find the right person.
- All records of the duplicate come along, not just the one that was reviewed.
- Clearing the pointer undoes the merge.

A duplicate can only point to a `PRIMARY`, so chains and loops are impossible and finding the primary takes one step. `status` is generated from `merged_into_id`, so the two can never disagree. To merge a person who already has duplicates, first point those duplicates to the new primary, in the same transaction.

All records of a primary person:

```sql
SELECT r.*
FROM patient_record r
JOIN person p ON p.id = r.person_id
WHERE :primary_id IN (p.id, p.merged_into_id);
```

### What ensures uniqueness and consistency

| Constraint | Why |
|---|---|
| `source_system (code)` | Each hospital is registered once |
| `patient_record (source_system_id, mrn)` | An MRN is unique only within its hospital |
| `patient_identifier (patient_record_id, type, normalized_value)` | A record cannot list the same identifier twice |
| `person (merged_into_id, target_status)` → `person (id, status)` | A merge target must be a `PRIMARY` person |
| `match_decision (patient_record_id, candidate_person_id)`, open reviews only | The same pair cannot be queued for review twice |

The national ID is the Individual Healthcare Identifier (IHI). A Medicare card number would not work here, because family members can share one card.

National ID, phone and email are deliberately **not** unique across records. Two hospitals can send the same national ID for one person, and family members often share a phone or email.

### Why UUID keys

Every table uses a `UUID` primary key. The backend is expected to create UUIDv7 values. If a writer leaves the ID out, the database fills in a random UUIDv4.

- **A wrong ID is unlikely to reach a real patient.** With sequential numbers, mistyping 1002 as 1003 probably finds someone else's record.
- **Mixed-up IDs are rejected.** A record ID used as a person ID fails the foreign key. With sequential numbers, it would often be accepted.
- **IDs can be shared.** Hospitals can store a person's ID without learning how many patients exist or being able to guess other IDs.
- **Databases can be merged** without renumbering.

The cost is 16 bytes per ID instead of 8, and IDs that are harder to read. UUIDv7 values are ordered by time, which avoids most of the slow index inserts that random UUIDs cause. They also reveal roughly when a row was created, which is acceptable here.

Creating IDs in the backend works on PostgreSQL 17 and earlier, which have no built-in UUIDv7 function. It also means a person, their record and its identifiers can be prepared together before saving. The risk is that every writer must create good IDs, so:

- Only the backend creates IDs. It never accepts a new person's ID from a browser or hospital.
- The primary key rejects duplicates. New rows must use a plain `INSERT`, because an upsert could change an existing patient.

UUIDs do not prevent duplicate patients; the unique constraints and the matcher do that. They do not replace permission checks either.

### Indexes for finding candidates

| Index | Finds |
|---|---|
| `patient_identifier (type, normalized_value)` | Records sharing a phone, email or national ID |
| `patient_record (date_of_birth, normalized_name)` | Records sharing both name and date of birth |
| `patient_record (person_id)` | All records of one person |
| `person (merged_into_id)` | All duplicates of one person |

A match needs at least two of name, date of birth, phone and email. Any such pair either includes a phone or email, or is exactly name and date of birth. The first two indexes therefore find every possible match without scanning all patients.

### Candidate query

This loads the records the matcher needs, using normalized input values:

```sql
WITH hits AS (
    SELECT patient_record_id AS id
    FROM patient_identifier
    WHERE (type = 'PHONE' AND normalized_value = ANY (:phones))
       OR (type = 'EMAIL' AND normalized_value = ANY (:emails))
       OR (type = 'NATIONAL_ID' AND normalized_value = :ihi)
    UNION
    SELECT id FROM patient_record
    WHERE date_of_birth = :dob AND normalized_name = :name
), people AS (
    SELECT DISTINCT coalesce(p.merged_into_id, p.id) AS primary_id
    FROM hits
    JOIN patient_record r ON r.id = hits.id
    JOIN person p ON p.id = r.person_id
)
SELECT people.primary_id, r.*   -- primary_id is the matcher's personId
FROM people
JOIN person p ON people.primary_id IN (p.id, p.merged_into_id)
JOIN patient_record r ON r.person_id = p.id;
```

It returns every record of each person found, not only the records that matched, because a different IHI on any of them must block an `AUTO_MATCH`. Their phones, emails and IHIs are then loaded from `patient_identifier`.

## 2. Matching algorithm

**Step 1: normalize.**

| Field | Rule | Example |
|---|---|---|
| Name | Reorder "Last, First"; ignore case, accents, punctuation and extra spaces | `DOE, José` → `jose doe` |
| Phone | Keep digits; convert national format to international | `0491 570-006` → `61491570006` |
| Email | Trim and lowercase | ` Jane@Example.com ` → `jane@example.com` |

**Step 2: count matching fields** out of name, date of birth, phone and email. A missing value never counts as a match.

**Step 3: decide.**

| Matching fields | Decision |
|---|---|
| Name + date of birth + (phone or email) | `AUTO_MATCH` |
| Any other combination of 2 or more | `REVIEW` |
| 0 or 1, but the same IHI | `REVIEW` |
| 0 or 1 | `NO_MATCH` |

**The IHI rule extends the basic "two of four fields" rule.** Someone who has changed their name, phone and email may match on date of birth alone. A shared IHI is too strong a signal to ignore, but it could also be a data entry error, so a person decides. It never causes an `AUTO_MATCH` by itself.

Three safety rules turn an `AUTO_MATCH` into a `REVIEW`:

- Both records have an IHI, and they are different.
- The record matches more than one person strongly enough for `AUTO_MATCH`.
- A different person already has the same IHI.

**Why not auto-match on any three fields?** Twins can share a date of birth, phone and email. A wrong link mixes two people's medical histories, which is worse than the cost of a manual review.

## 3. Samples

Existing person `P-001` (a short ID for readability; real IDs are UUIDs):

| Name | Date of birth | Phone | Email |
|---|---|---|---|
| Jane Doe | 1990-04-12 | +61 491 570 006 | jane.doe@example.com |

Incoming records:

| Sample | Name | Date of birth | Phone | Email | Expected |
|---|---|---|---|---|---|
| 1. Same patient, different formatting | DOE, Jane | 1990-04-12 | 0491 570 006 | Jane.Doe@Example.com | `AUTO_MATCH` |
| 2. Twin sharing phone and email | Emma Doe | 1990-04-12 | 0491570006 | jane.doe@example.com | `REVIEW` |
| Bonus. Unrelated person, same name | Jane Doe | 1975-09-30 | 0491 570 156 | jd75@example.com | `NO_MATCH` |

Actual output:

```
Sample 1: same patient, different formatting
  -> AUTO_MATCH
     P-001 matched on [NAME, DOB, PHONE, EMAIL]
Sample 2: twin sharing the family's phone and email
  -> REVIEW
     P-001 matched on [DOB, PHONE, EMAIL]
Bonus: unrelated person with the same name
  -> NO_MATCH
```

## 4. Handling each decision

| Decision | Action |
|---|---|
| `AUTO_MATCH` | Store the record under the matched person |
| `REVIEW` | Store it under a new person for now; if a reviewer confirms the match, merge that person into the matched one |
| `NO_MATCH` | Store it under a new person |

The matcher expects each existing record to carry its primary person's ID, which the candidate query returns. Otherwise, a merged person would look like two people.

### Two hospitals sending the same new patient at once

Without protection, both transactions search, neither sees the other's unsaved record, and each creates a person. A unique constraint cannot prevent this, because families share phones and emails.

The solution is to lock the values used for matching before searching. The second transaction then waits until the first has saved, and finds the new person.

```sql
BEGIN;   -- READ COMMITTED, the default

-- 1. lock
SELECT pg_advisory_xact_lock(key)
FROM (
    SELECT DISTINCT hashtextextended(value, 0) AS key
    FROM unnest(:match_values) AS value
    ORDER BY key
) AS keys;

-- 2. run the candidate query, match, and save

COMMIT;   -- releases the locks
```

`:match_values` holds the record's normalized values, each with its type: `PHONE:61491570006`, `EMAIL:jane@example.com`, `NATIONAL_ID:AB1` and `NAME_DOB:jane doe:1990-04-12`.

- **It covers every possible match.** Two records can only match if they share at least one of these values, for the same reason that the candidate query finds every match.
- **Unrelated patients do not wait** for each other.
- **The order matters.** Without `ORDER BY`, two transactions could each hold a lock that the other needs.
- **`READ COMMITTED` matters.** The search must be a separate statement after the lock, so that it sees what the other transaction saved.
- **Every writer must take the locks,** for updates as well as new records. The database does not enforce this.

## 5. Why similar names do not count as a match

Names must be equal after normalization, so "Jon" and "John" are different names. This is deliberate.

- **Little is lost.** If two other fields match, the record already goes to `REVIEW`. Only a similar name with exactly one other matching field is missed.
- **Similar is not the same.** Relatives and unrelated people often have similar names, so a loose comparison would add many false reviews.
- **It needs tuning.** A similarity threshold should be chosen using real, labelled data, which this project does not have.

To extend it, compare names with a similarity measure such as Jaro-Winkler, plus a nickname list. A similar name with one other matching field would then give `REVIEW`, never `AUTO_MATCH`. The database would also need a fuzzy name index, such as PostgreSQL's `pg_trgm`, to find these candidates.

## 6. Known limits

- Only the latest data from each hospital is kept, not the original messages or earlier versions. A past decision therefore cannot always be explained from the data it was based on.
- Merge history is not kept. If a person with duplicates is merged and the merge is later undone, their former duplicates stay with the new primary.
- National-format phone numbers are assumed to be Australian (`DEFAULT_COUNTRY_CODE`, 61). Local numbers without an area code are not completed.
- IHIs are compared, but their format and check digit are not validated.
- The matcher works on records in memory. The candidate query and the locks are not connected to the Java code, and saving decisions is not implemented.
- The locks cover values, not people. Two records that join the same existing person through different values do not wait for each other, so a conflicting IHI that arrives at that moment can be missed.
