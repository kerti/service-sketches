-- Checks schema.sql constraints. Use an empty, throwaway database.
\set ON_ERROR_STOP on

-- Readable test IDs
CREATE FUNCTION u(n int) RETURNS uuid LANGUAGE sql IMMUTABLE AS
$$ SELECT ('00000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid $$;

-- Passes only if q fails with the given SQLSTATE
CREATE FUNCTION rejects(q text, code text) RETURNS text LANGUAGE plpgsql AS $$
BEGIN
    BEGIN EXECUTE q;
    EXCEPTION WHEN OTHERS THEN
        IF SQLSTATE = code THEN RETURN 'PASS rejected ' || code; END IF;
        RAISE;
    END;
    RAISE EXCEPTION 'was accepted: %', q;
END $$;

CREATE FUNCTION expect(label text, got bigint, want bigint) RETURNS text LANGUAGE plpgsql AS $$
BEGIN
    IF got <> want THEN RAISE EXCEPTION '%: got %, want %', label, got, want; END IF;
    RETURN 'PASS ' || label;
END $$;

-- Valid data: systems 1-2, persons 11-12, records 21-23
INSERT INTO source_system (id, code, name) VALUES (u(1), 'A', 'Hospital A'), (u(2), 'B', 'Hospital B');
INSERT INTO person (id) VALUES (u(11)), (u(12));
INSERT INTO patient_record (id, person_id, source_system_id, mrn, full_name, normalized_name, date_of_birth) VALUES
    (u(21), u(11), u(1), '100', 'Jane Doe',  'jane doe', '1990-04-12'),
    (u(22), u(11), u(2), '100', 'DOE, Jane', 'jane doe', '1990-04-12'),   -- same MRN, other hospital
    (u(23), u(12), u(1), '101', 'Emma Doe',  'emma doe', '1990-04-12');
INSERT INTO patient_identifier (patient_record_id, type, value, normalized_value) VALUES
    (u(21), 'NATIONAL_ID', 'AB1', 'AB1'),
    (u(22), 'NATIONAL_ID', 'ab-1', 'AB1'),               -- same ID, other hospital
    (u(21), 'PHONE', '0491 570 006', '61491570006'),
    (u(21), 'PHONE', '0491 570 156', '61491570156'),     -- second phone
    (u(23), 'PHONE', '0491 570 006', '61491570006');     -- shared phone
INSERT INTO match_decision (patient_record_id, candidate_person_id, decision) VALUES
    (u(22), u(11), 'AUTO_MATCH'), (u(23), u(11), 'REVIEW'), (u(21), NULL, 'NO_MATCH');

SELECT expect('two linked records', count(*), 2) FROM patient_record WHERE person_id = u(11);
SELECT expect('default ID filled in', count(DISTINCT id), 5) FROM patient_identifier;

SELECT 'duplicate ID: ' || rejects($q$INSERT INTO person (id) VALUES (u(11))$q$, '23505');
SELECT 'duplicate MRN: ' || rejects($q$INSERT INTO patient_record (person_id, source_system_id, mrn, full_name, normalized_name)
    VALUES (u(12), u(1), '100', 'x', 'x')$q$, '23505');
SELECT 'duplicate hospital: ' || rejects($q$INSERT INTO source_system (code, name) VALUES ('A', 'x')$q$, '23505');
SELECT 'duplicate identifier: ' || rejects($q$INSERT INTO patient_identifier (patient_record_id, type, value, normalized_value)
    VALUES (u(21), 'PHONE', 'x', '61491570006')$q$, '23505');
SELECT 'unknown type: ' || rejects($q$INSERT INTO patient_identifier (patient_record_id, type, value, normalized_value)
    VALUES (u(21), 'FAX', '1', '1')$q$, '23514');
SELECT 'record ID used as person ID: ' || rejects($q$UPDATE patient_record SET person_id = u(22) WHERE id = u(21)$q$, '23503');
SELECT 'duplicate open review: ' || rejects($q$INSERT INTO match_decision (patient_record_id, candidate_person_id, decision)
    VALUES (u(23), u(11), 'REVIEW')$q$, '23505');
SELECT 'review without candidate: ' || rejects($q$INSERT INTO match_decision (patient_record_id, decision)
    VALUES (u(23), 'REVIEW')$q$, '23514');
SELECT 'half-recorded review: ' || rejects($q$UPDATE match_decision SET review_outcome = 'SAME_PERSON'
    WHERE decision = 'REVIEW'$q$, '23514');
SELECT 'note without outcome: ' || rejects($q$UPDATE match_decision SET review_note = 'x'
    WHERE decision = 'REVIEW'$q$, '23514');

-- Reviewer confirms: merge person 12 into 11, records stay put
UPDATE match_decision SET review_outcome = 'SAME_PERSON', reviewed_by = 'reviewer', reviewed_at = now(),
    review_note = 'Same person after a name change' WHERE decision = 'REVIEW';
UPDATE person SET merged_into_id = u(11) WHERE id = u(12);
SELECT expect('three linked records after merge', count(*), 3)
    FROM patient_record r JOIN person p ON p.id = r.person_id WHERE u(11) IN (p.id, p.merged_into_id);
SELECT expect('old person is DUPLICATE', count(*), 1) FROM person WHERE id = u(12) AND status = 'DUPLICATE';

INSERT INTO person (id) VALUES (u(13));
SELECT 'merge into a duplicate: ' || rejects($q$UPDATE person SET merged_into_id = u(12) WHERE id = u(13)$q$, '23503');
SELECT 'merge loop: ' || rejects($q$UPDATE person SET merged_into_id = u(12) WHERE id = u(11)$q$, '23503');
SELECT 'merge into itself: ' || rejects($q$UPDATE person SET merged_into_id = u(13) WHERE id = u(13)$q$, '23503');
SELECT 'merge a person who has duplicates: ' || rejects($q$UPDATE person SET merged_into_id = u(13) WHERE id = u(11)$q$, '23503');
SELECT 'status set by hand: ' || rejects($q$UPDATE person SET status = 'PRIMARY' WHERE id = u(12)$q$, '428C9');

-- Repoint duplicates first, then merge
BEGIN;
UPDATE person SET merged_into_id = u(13) WHERE merged_into_id = u(11);
UPDATE person SET merged_into_id = u(13) WHERE id = u(11);
COMMIT;
SELECT expect('both now point to person 13', count(*), 2) FROM person WHERE merged_into_id = u(13);

UPDATE person SET merged_into_id = NULL WHERE id = u(12);
SELECT expect('undo gives the person their record back', count(*), 1)
    FROM patient_record r JOIN person p ON p.id = r.person_id WHERE p.id = u(12) AND p.status = 'PRIMARY';
