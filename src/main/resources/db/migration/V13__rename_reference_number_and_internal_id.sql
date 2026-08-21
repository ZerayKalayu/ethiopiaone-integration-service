-- Rename business application reference number
ALTER TABLE citizen_applications
    RENAME COLUMN reference_number TO application_number;


-- Rename internal primary key
ALTER TABLE citizen_applications
    RENAME COLUMN internal_id TO id;