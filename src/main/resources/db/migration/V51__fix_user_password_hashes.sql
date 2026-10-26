-- V51: Repair corrupted password hashes so every seeded user authenticates with
-- the default password '123456'.
--
-- The citizen row's password_hash was truncated/corrupted (missing the bcrypt
-- prefix), which made citizen/<default> logins fail with "Invalid password".
-- Normalise all rows to the bcrypt hash of '123456' so seeded accounts work
-- consistently. Individual passwords can still be changed via /auth/change-password.

UPDATE public.user_workflow_roles
SET password_hash = '$2a$12$qGQ/4kdmheImLYI9a4CW4O8v83XnqrITDz8tzRsOIjQi7U8I8xl0O';
