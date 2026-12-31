-- Simplified Master Patient Index (PostgreSQL)
-- IDs: backend sends UUIDv7; v4 default if omitted

-- Hospitals
CREATE TABLE source_system (
    id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code  TEXT NOT NULL UNIQUE,
    name  TEXT NOT NULL
);

-- One identity; DUPLICATE points to its PRIMARY
CREATE TABLE person (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    merged_into_id  UUID,
    status          TEXT NOT NULL GENERATED ALWAYS AS
        (CASE WHEN merged_into_id IS NULL THEN 'PRIMARY' ELSE 'DUPLICATE' END) STORED,
    target_status   TEXT GENERATED ALWAYS AS   -- for the FK only
        (CASE WHEN merged_into_id IS NOT NULL THEN 'PRIMARY' END) STORED,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (id, status),
    -- target must be PRIMARY: no chains, no loops
    FOREIGN KEY (merged_into_id, target_status) REFERENCES person (id, status)
);

CREATE INDEX idx_person_merged_into ON person (merged_into_id);

-- Latest demographics from one hospital; maps its MRN to a person
CREATE TABLE patient_record (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    person_id         UUID NOT NULL REFERENCES person (id),
    source_system_id  UUID NOT NULL REFERENCES source_system (id),
    mrn               TEXT NOT NULL,
    full_name         TEXT NOT NULL,
    normalized_name   TEXT NOT NULL,
    date_of_birth     DATE,
    sex               TEXT,
    address           TEXT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),   -- backend sets it on update
    UNIQUE (source_system_id, mrn)   -- MRN unique per hospital only
);

CREATE INDEX idx_record_person   ON patient_record (person_id);
CREATE INDEX idx_record_dob_name ON patient_record (date_of_birth, normalized_name);

-- Not unique across records: families share phones, hospitals share national IDs
-- NATIONAL_ID = IHI, not Medicare (cards are shared)
CREATE TABLE patient_identifier (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_record_id  UUID NOT NULL REFERENCES patient_record (id) ON DELETE CASCADE,
    type               TEXT NOT NULL CHECK (type IN ('NATIONAL_ID', 'PHONE', 'EMAIL')),
    value              TEXT NOT NULL,
    normalized_value   TEXT NOT NULL,
    UNIQUE (patient_record_id, type, normalized_value)
);

CREATE INDEX idx_identifier_lookup ON patient_identifier (type, normalized_value);

-- Audit trail + review queue
CREATE TABLE match_decision (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_record_id    UUID NOT NULL REFERENCES patient_record (id),
    candidate_person_id  UUID REFERENCES person (id),
    decision             TEXT NOT NULL CHECK (decision IN ('AUTO_MATCH', 'REVIEW', 'NO_MATCH')),
    matched_fields       TEXT[] NOT NULL DEFAULT '{}',
    review_outcome       TEXT CHECK (review_outcome IN ('SAME_PERSON', 'DIFFERENT_PERSON')),
    reviewed_by          TEXT,
    reviewed_at          TIMESTAMPTZ,
    review_note          TEXT,   -- optional: reviewer's reasoning
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- candidate required unless NO_MATCH
    CHECK ((decision = 'NO_MATCH') = (candidate_person_id IS NULL)),
    -- review: open or fully recorded
    CHECK (num_nonnulls(review_outcome, reviewed_by, reviewed_at) IN (0, 3)),
    CHECK (decision = 'REVIEW' OR review_outcome IS NULL),
    CHECK (review_note IS NULL OR review_outcome IS NOT NULL)
);

CREATE INDEX idx_decision_record    ON match_decision (patient_record_id);
CREATE INDEX idx_decision_candidate ON match_decision (candidate_person_id);

-- One open review per pair
CREATE UNIQUE INDEX uq_open_review ON match_decision (patient_record_id, candidate_person_id)
    WHERE decision = 'REVIEW' AND review_outcome IS NULL;
