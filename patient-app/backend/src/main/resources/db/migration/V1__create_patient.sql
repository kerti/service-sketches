CREATE SEQUENCE patient_pid_seq;

CREATE TABLE patient (
    -- system identifier; meant to be readable by machines
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- human identifier; meant to be readable by humans, with regex check
    pid TEXT NOT NULL UNIQUE CHECK (pid ~ '^P[0-9]{8,}$'),
    first_name TEXT NOT NULL,
    last_name TEXT NOT NULL,
    date_of_birth DATE NOT NULL,
    gender TEXT NOT NULL,
    phone TEXT NOT NULL,
    address TEXT NOT NULL,
    suburb TEXT NOT NULL,
    state TEXT NOT NULL,
    postcode TEXT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_patient_name ON patient (last_name, first_name, pid);
