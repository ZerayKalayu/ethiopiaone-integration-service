-- V39__custom_wf_dmn.sql
-- DMN store for the Camunda-free custom workflow engine.
--
-- The custom engine's `decision-eval` topic (fed by a <businessRuleTask> with
-- <ethio:calledDecision decisionId="..."/>) previously only knew the hard-coded
-- `businessEligibility` table in DecisionEvaluator. The DMN kernel
-- (DmnXmlParser + DmnDecisionEvaluator) can evaluate real .dmn documents, but
-- the documents had nowhere to live: they only existed as
-- src/main/resources/*.dmn, which the custom engine never reads.
--
-- This is the custom engine's counterpart to Camunda's decision store. One row
-- is one deployed decision requirements graph, versioned exactly like
-- custom_wf_definition:
--
--   * dmn_key      the <definitions id> (e.g. PassportServiceFee_Definitions);
--                  the deploy-time identity, so re-deploying an edited table
--                  appends a new version instead of overwriting (history is
--                  what lets a finished instance be explained later)
--   * dmn_xml      the verbatim document, kept so a re-parse is always possible
--                  and so the UI can render it
--   * decision_ids the decision ids contained in the graph, denormalised at
--                  deploy time. A BPMN node references a *decision id*, not a
--                  graph, so this is the column the engine resolves against;
--                  it is a GIN-indexed array so the lookup is a single indexed
--                  query instead of parsing every graph on every decision-eval
--
-- Resolving a decisionId therefore takes the highest version of the highest
-- deployed-at active graph that contains it — newest graph wins, which is the
-- same "highest version" rule custom_wf_definition uses for processes.

CREATE TABLE public.custom_wf_dmn (
    id            BIGSERIAL    NOT NULL,
    dmn_key       VARCHAR(255) NOT NULL,
    name          VARCHAR(255),
    namespace     VARCHAR(255),
    version       INTEGER      NOT NULL,
    dmn_xml       TEXT         NOT NULL,
    decision_ids  TEXT[]       NOT NULL DEFAULT '{}',
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    deployed_at   TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_custom_wf_dmn PRIMARY KEY (id),
    CONSTRAINT uq_custom_wf_dmn_key_version UNIQUE (dmn_key, version)
);

CREATE INDEX idx_custom_wf_dmn_dmn_key
    ON public.custom_wf_dmn (dmn_key);

-- GIN, not btree: the engine asks "which graph declares this decision id?",
-- i.e. an "= ANY(decision_ids)" containment test.
CREATE INDEX idx_custom_wf_dmn_decision_ids
    ON public.custom_wf_dmn USING GIN (decision_ids);

CREATE INDEX idx_custom_wf_dmn_deployed_at
    ON public.custom_wf_dmn (deployed_at DESC);
