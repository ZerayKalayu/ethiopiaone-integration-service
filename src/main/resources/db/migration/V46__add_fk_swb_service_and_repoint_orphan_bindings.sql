-- V46__add_fk_swb_service_and_repoint_orphan_bindings.sql
--
-- Amendment A7 of the "Schema Proposal (APPROVED WITH AMENDMENTS (v3))"
-- section in AGENTS.md (§6) -- specifically the half that needs NO operator
-- decision. A7 has four parts; this migration ships three of them and
-- deliberately defers the fourth:
--
--   1. ADD fk_swb_service   service_id -> public_service(id), NOT VALID  (here)
--   2. REPOINT the orphans that match exactly one catalog service  (here)
--   3. DELETE the orphans that no citizen_application names        (here)
--   4. the orphan RAISE EXCEPTION gate  +  VALIDATE CONSTRAINT     (V47)
--
-- WHY PART 4 IS NOT HERE (read before "fixing" this by moving it in):
-- The gate exists to stop the migration rather than guess, and on the current
-- dev database it WOULD stop it. Steps 2+3 resolve 11 of the 18 orphans
-- (3 repoints + 8 deletes). The other 7 are each named by live
-- citizen_applications -- 61 rows in total (Immigration 23, Civil Registration
-- 18, Custom Passport 8, Business 8, Passport with DMN Fee 2, Health Permit 1,
-- Atlas Sample 1) -- and have no public_service row, so step 3's safety net
-- correctly keeps them and the step-4 gate would RAISE and roll the whole
-- migration back.
--
-- Those 7 categories are cleared by the data-completeness work in AGENTS.md,
-- which gives them real catalog rows through the seeding path (A4/A11) -- the
-- order A7 itself prescribes ("cleanup over backfill"; the categories that must
-- survive get real rows through seeding, not through this migration). Shipping
-- the gate here would invert that order: A7 first, data completeness second.
--
-- A NOT VALID foreign key is still a real constraint. PostgreSQL skips only the
-- scan of the rows that already existed; every INSERT and UPDATE from this
-- point on is checked, and an insert carrying a synthetic service_id dies with
-- 23503. That is what makes the already-shipped code safe to deploy against
-- this migration (A13 -- seedFromConfig never inserts; ServiceAutoBindingService
-- only ever writes real public_service ids), and it is why the FK lands now
-- while only the scan of legacy rows waits for V47.
--
-- This file is data + one constraint. It is safe on a populated database
-- (A12) and on a fresh one (§36) -- on an empty database every step below is
-- a no-op, so the whole chain still replays from nothing.

-- ===========================================================================
-- 1. fk_swb_service, added NOT VALID
-- ===========================================================================
--
-- Added BEFORE the data step on purpose, so the statement that repoints the
-- rows below is already checked against the constraint it is repairing.
--
-- NOT VALID is required rather than stylistic: 18 pre-existing rows carry
-- synthetic service_ids from WorkflowBindingService.stableServiceId()
-- = UUID.nameUUIDFromBytes("service-category:" + category), which match no
-- public_service row, so a validating FK cannot be created at all until the
-- data step has run. The data step is what removes them, so the scan is
-- what V47 performs.
ALTER TABLE public.service_workflow_binding
    ADD CONSTRAINT fk_swb_service
        FOREIGN KEY (service_id) REFERENCES public.public_service (id)
        ON DELETE RESTRICT NOT VALID;

-- ===========================================================================
-- 2. REPOINT
-- ===========================================================================
--
-- A binding whose bpmn_process_id is matched by exactly one catalog service is
-- repointed at that service's real id. The count(*) = 1 guard keeps this
-- deterministic: where two services share a bpmn_process_id nothing is guessed,
-- and the row falls through to step 3.
--
-- TWO dedup guards, both required by uq_swb_service_type
-- (UNIQUE NULLS NOT DISTINCT (service_id, service_type)):
--   (a) rn = 1 picks at most ONE source row per target service_id. Several
--       bindings can carry the same bpmn_process_id (three
--       process-passport-application rows here), and without (a) the UPDATE
--       below would move all of them onto one service_id, and since they all
--       have service_type NULL the NULLS NOT DISTINCT unique would reject the
--       second row - the UPDATE would fail mid-statement and take the
--       migration with it. The rows that lose the race fall through to step 3.
--   (b) the NOT EXISTS excludes any target service_id that a surviving binding
--       already occupies, which is the same unique violation arriving from the
--       other side - the colliding row is not one of the orphans, so (a) cannot
--       see it. PASSPORT_APP (bbbbbbb1-…-0001) is already bound by the
--       passport-example-review row, so its three orphan process-passport-
--       application bindings must not be repointed onto it at all.
UPDATE public.service_workflow_binding b
   SET service_id = c.new_service_id
  FROM (
        SELECT o.id            AS binding_id,
               t.service_id    AS new_service_id,
               row_number() OVER (PARTITION BY t.service_id ORDER BY o.id) AS rn
          FROM public.service_workflow_binding o
          JOIN (SELECT bpmn_process_id,
                       min(id::text)::uuid AS service_id
                  FROM public.public_service
                 WHERE bpmn_process_id IS NOT NULL
                 GROUP BY bpmn_process_id
                HAVING count(*) = 1) t
            ON t.bpmn_process_id = o.bpmn_process_id
         WHERE NOT EXISTS (SELECT 1 FROM public.public_service s
                            WHERE s.id = o.service_id)
       ) c
 WHERE b.id = c.binding_id
   AND c.rn = 1
   AND NOT EXISTS (SELECT 1 FROM public.service_workflow_binding lb
                    WHERE lb.service_id = c.new_service_id);

-- ===========================================================================
-- 3. DELETE what step 2 could not fix
-- ===========================================================================
--
-- A synthetic id that no catalog row backs and that no live application points
-- at. The second NOT EXISTS is a hard safety net - a binding an existing
-- citizen_application still names is never deleted by this migration; those
-- rows are exactly what V47's gate reports.
--
-- Step 2 must have run first: rows it repointed are no longer orphans here
-- (Foreign Trade License is both a repoint target and a stray, so ordering is
-- load-bearing, not cosmetic).
DELETE FROM public.service_workflow_binding b
 WHERE NOT EXISTS (SELECT 1 FROM public.public_service s  WHERE s.id = b.service_id)
   AND NOT EXISTS (SELECT 1 FROM public.citizen_applications a
                    WHERE a.service_id = b.service_id);

-- ===========================================================================
-- 4. REPORT the orphans that are still held  (V46's half of A7 step 3)
-- ===========================================================================
--
-- Platform Rule 4: never continue silently. This is the gate's warning WITHOUT
-- its RAISE EXCEPTION - a NOTICE, not an exception, so the migration commits
-- and the operator still sees exactly what is left and why. The RAISE moves to
-- V47 together with VALIDATE CONSTRAINT.
DO $$
DECLARE
    orphans bigint;
    held    text;
BEGIN
    SELECT count(*) INTO orphans
      FROM public.service_workflow_binding b
     WHERE NOT EXISTS (SELECT 1 FROM public.public_service s WHERE s.id = b.service_id);

    IF orphans > 0 THEN
        SELECT coalesce(string_agg(
                   b.service_category || ' (' ||
                   (SELECT count(*) FROM public.citizen_applications a
                     WHERE a.service_id = b.service_id) || ')', ', '
                   ORDER BY b.service_category), 'none')
          INTO held
          FROM public.service_workflow_binding b
         WHERE NOT EXISTS (SELECT 1 FROM public.public_service s WHERE s.id = b.service_id);

        RAISE NOTICE
            'A7 (V46): % orphan service_workflow_binding row(s) remain, each referenced by a live citizen_application: %. fk_swb_service stays NOT VALID; V47 runs the gate and VALIDATE CONSTRAINT once data completeness gives those categories real public_service rows.',
            orphans, held;
    ELSE
        RAISE NOTICE 'A7 (V46): zero orphans remain; V47 can gate and VALIDATE immediately.';
    END IF;
END $$;

-- ===========================================================================
-- 5. VALIDATE CONSTRAINT -- SHIPPED IN V47, not here.  See the file header.
-- ===========================================================================
--
-- ALTER TABLE public.service_workflow_binding
--     VALIDATE CONSTRAINT fk_swb_service;
--
-- VALIDATE takes a SHARE UPDATE EXCLUSIVE lock, so it re-scans without blocking
-- writes, and it can run on its own once the gate reports zero orphans. Leaving
-- the constraint unvalidated between V46 and V47 is the known cost of the split;
-- what is NOT given up is enforcement of every new write, which the NOT VALID
-- FK above already provides.
