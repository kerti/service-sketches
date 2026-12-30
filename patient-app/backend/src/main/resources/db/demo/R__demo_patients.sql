-- invented patients; phone numbers are reserved for fiction
-- only fills an empty table
INSERT INTO patient (pid, first_name, last_name, date_of_birth, gender, phone, address, suburb, state, postcode)
SELECT pid, first_name, last_name, date_of_birth::date, gender, phone, address, suburb, state, postcode
FROM (VALUES
    ('P00000018', 'Jack',   'Smith',    '1951-09-08', 'MALE',       '0491570156', '3 Example Street',   'Melbourne',     'VIC', '3000'),
    ('P00000026', 'Amelia', 'Williams', '1953-05-01', 'FEMALE',     '0491570157', '6 Example Street',   'Brisbane City', 'QLD', '4000'),
    ('P00000034', 'Noah',   'Singh',    '1954-12-23', 'MALE',       '0491570158', '9 Example Street',   'Adelaide',      'SA',  '5000'),
    ('P00000042', 'Isla',   'O''Brien', '1956-08-15', 'FEMALE',     '0491570159', '12 Example Street',  'Perth',         'WA',  '6000'),
    ('P00000059', 'Leo',    'Taylor',   '1958-04-08', 'MALE',       '0491570006', '15 Example Street',  'Hobart',        'TAS', '7000'),
    ('P00000067', 'Mia',    'Chen',     '1959-11-30', 'FEMALE',     '0491570156', '18 Example Street',  'Darwin City',   'NT',  '0800'),
    ('P00000075', 'Arjun',  'Nguyen',   '1961-07-23', 'MALE',       '0491570157', '21 Example Street',  'Canberra',      'ACT', '2601'),
    ('P00000083', 'Grace',  'Smith',    '1963-03-16', 'NOT_STATED', '0491570158', '24 Example Street',  'Sydney',        'NSW', '2000'),
    ('P00000091', 'Robin',  'Williams', '1964-11-06', 'NON_BINARY', '0491570159', '27 Example Street',  'Melbourne',     'VIC', '3000'),
    ('P00000109', 'Alex',   'Singh',    '1966-06-30', 'OTHER',      '0491570006', '30 Example Street',  'Brisbane City', 'QLD', '4000'),
    ('P00000117', 'Olivia', 'O''Brien', '1968-02-21', 'FEMALE',     '0491570156', '33 Example Street',  'Adelaide',      'SA',  '5000'),
    ('P00000125', 'Jack',   'Taylor',   '1969-10-14', 'MALE',       '0491570157', '36 Example Street',  'Perth',         'WA',  '6000'),
    ('P00000133', 'Amelia', 'Chen',     '1971-06-07', 'FEMALE',     '0491570158', '39 Example Street',  'Hobart',        'TAS', '7000'),
    ('P00000141', 'Noah',   'Nguyen',   '1973-01-28', 'MALE',       '0491570159', '42 Example Street',  'Darwin City',   'NT',  '0800'),
    ('P00000158', 'Isla',   'Smith',    '1974-09-21', 'FEMALE',     '0491570006', '45 Example Street',  'Canberra',      'ACT', '2601'),
    ('P00000166', 'Leo',    'Williams', '1976-05-14', 'MALE',       '0491570156', '48 Example Street',  'Sydney',        'NSW', '2000'),
    ('P00000174', 'Mia',    'Singh',    '1978-01-05', 'FEMALE',     '0491570157', '51 Example Street',  'Melbourne',     'VIC', '3000'),
    ('P00000182', 'Arjun',  'O''Brien', '1979-08-29', 'MALE',       '0491570158', '54 Example Street',  'Brisbane City', 'QLD', '4000'),
    ('P00000190', 'Grace',  'Taylor',   '1981-04-21', 'NOT_STATED', '0491570159', '57 Example Street',  'Adelaide',      'SA',  '5000'),
    ('P00000208', 'Robin',  'Chen',     '1982-12-13', 'NON_BINARY', '0491570006', '60 Example Street',  'Perth',         'WA',  '6000'),
    ('P00000216', 'Alex',   'Nguyen',   '1984-08-05', 'OTHER',      '0491570156', '63 Example Street',  'Hobart',        'TAS', '7000'),
    ('P00000224', 'Olivia', 'Smith',    '1986-03-29', 'FEMALE',     '0491570157', '66 Example Street',  'Darwin City',   'NT',  '0800'),
    ('P00000232', 'Jack',   'Williams', '1987-11-20', 'MALE',       '0491570158', '69 Example Street',  'Canberra',      'ACT', '2601'),
    ('P00000240', 'Amelia', 'Singh',    '1989-07-13', 'FEMALE',     '0491570159', '72 Example Street',  'Sydney',        'NSW', '2000'),
    ('P00000257', 'Noah',   'O''Brien', '1991-03-06', 'MALE',       '0491570006', '75 Example Street',  'Melbourne',     'VIC', '3000'),
    ('P00000265', 'Isla',   'Taylor',   '1992-10-27', 'FEMALE',     '0491570156', '78 Example Street',  'Brisbane City', 'QLD', '4000'),
    ('P00000273', 'Leo',    'Chen',     '1994-06-20', 'MALE',       '0491570157', '81 Example Street',  'Adelaide',      'SA',  '5000'),
    ('P00000281', 'Mia',    'Nguyen',   '1996-02-11', 'FEMALE',     '0491570158', '84 Example Street',  'Perth',         'WA',  '6000'),
    ('P00000299', 'Arjun',  'Smith',    '1997-10-04', 'MALE',       '0491570159', '87 Example Street',  'Hobart',        'TAS', '7000'),
    ('P00000307', 'Grace',  'Williams', '1999-05-28', 'NOT_STATED', '0491570006', '90 Example Street',  'Darwin City',   'NT',  '0800'),
    ('P00000315', 'Robin',  'Singh',    '2001-01-18', 'NON_BINARY', '0491570156', '93 Example Street',  'Canberra',      'ACT', '2601'),
    ('P00000323', 'Alex',   'O''Brien', '2002-09-11', 'OTHER',      '0491570157', '96 Example Street',  'Sydney',        'NSW', '2000'),
    ('P00000331', 'Olivia', 'Taylor',   '2004-05-04', 'FEMALE',     '0491570158', '99 Example Street',  'Melbourne',     'VIC', '3000'),
    ('P00000349', 'Jack',   'Chen',     '2005-12-26', 'MALE',       '0491570159', '102 Example Street', 'Brisbane City', 'QLD', '4000'),
    ('P00000356', 'Amelia', 'Nguyen',   '2007-08-19', 'FEMALE',     '0491570006', '105 Example Street', 'Adelaide',      'SA',  '5000'),
    ('P00000364', 'Noah',   'Smith',    '2009-04-11', 'MALE',       '0491570156', '108 Example Street', 'Perth',         'WA',  '6000'),
    ('P00000372', 'Isla',   'Williams', '2010-12-03', 'FEMALE',     '0491570157', '111 Example Street', 'Hobart',        'TAS', '7000'),
    ('P00000380', 'Leo',    'Singh',    '2012-07-26', 'MALE',       '0491570158', '114 Example Street', 'Darwin City',   'NT',  '0800'),
    ('P00000398', 'Mia',    'O''Brien', '2014-03-19', 'FEMALE',     '0491570159', '117 Example Street', 'Canberra',      'ACT', '2601'),
    ('P00000406', 'Arjun',  'Taylor',   '2015-11-10', 'MALE',       '0491570006', '120 Example Street', 'Sydney',        'NSW', '2000'),
    ('P00000414', 'Grace',  'Chen',     '2017-07-03', 'NOT_STATED', '0491570156', '123 Example Street', 'Melbourne',     'VIC', '3000'),
    ('P00000422', 'Robin',  'Nguyen',   '2019-02-24', 'NON_BINARY', '0491570157', '126 Example Street', 'Brisbane City', 'QLD', '4000'),
    ('P00000430', 'Alex',   'Smith',    '2020-10-17', 'OTHER',      '0491570158', '129 Example Street', 'Adelaide',      'SA',  '5000'),
    ('P00000448', 'Olivia', 'Williams', '2022-06-10', 'FEMALE',     '0491570159', '132 Example Street', 'Perth',         'WA',  '6000'),
    ('P00000455', 'Jack',   'Singh',    '2024-02-01', 'MALE',       '0491570006', '135 Example Street', 'Hobart',        'TAS', '7000')
) AS demo (pid, first_name, last_name, date_of_birth, gender, phone, address, suburb, state, postcode)
WHERE NOT EXISTS (SELECT 1 FROM patient);

-- the PIDs above use numbers 1 to 45; new patients continue after them
SELECT setval('patient_pid_seq', greatest(last_value, 45)) FROM patient_pid_seq;
