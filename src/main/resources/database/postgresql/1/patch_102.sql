-- The AI agent works through a task as the member who started it, asking the model and running the tools it calls. A run keeps what it was asked and how it ended, its steps keep the trace shown while it goes on. Runs are deleted after 30 days; what the agent used stays summed per month.
CREATE TABLE ember_schema.agent_run
(
    id             SERIAL PRIMARY KEY,
    station_id     INT         NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    member_id      INT         NOT NULL REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    toolset        TEXT        NOT NULL,
    input          JSONB       NOT NULL,
    vendor         TEXT        NOT NULL,
    model          TEXT        NOT NULL,
    status         TEXT        NOT NULL DEFAULT 'RUNNING'
        CHECK (status IN ('RUNNING', 'FINISHED', 'STOPPED', 'CUT_SHORT', 'FAILED', 'BROKEN_OFF')),
    limits_reached TEXT[]      NOT NULL DEFAULT '{}',
    summary        TEXT        NOT NULL DEFAULT '',
    input_tokens   BIGINT      NOT NULL DEFAULT 0,
    output_tokens  BIGINT      NOT NULL DEFAULT 0,
    started_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at    TIMESTAMPTZ
);

CREATE UNIQUE INDEX agent_run_one_running_per_member ON ember_schema.agent_run (member_id) WHERE status = 'RUNNING';
CREATE INDEX agent_run_member_started ON ember_schema.agent_run (member_id, started_at DESC);

COMMENT ON TABLE ember_schema.agent_run IS
    'One task the AI agent worked through for a member, with how it ended and the tokens it used. A member has at most one run going at a time.';
COMMENT ON COLUMN ember_schema.agent_run.station_id IS 'The station the run belongs to.';
COMMENT ON COLUMN ember_schema.agent_run.member_id IS 'The member who started the run and whose rights the agent acted with.';
COMMENT ON COLUMN ember_schema.agent_run.toolset IS 'Which kind of task the run is, such as QUESTIONS, deciding the tools and instructions it got.';
COMMENT ON COLUMN ember_schema.agent_run.input IS 'What the member asked for in the start dialog: the topic, the documents and the options.';
COMMENT ON COLUMN ember_schema.agent_run.vendor IS 'The AI provider the run talked to.';
COMMENT ON COLUMN ember_schema.agent_run.model IS 'The model of the provider the run talked to.';
COMMENT ON COLUMN ember_schema.agent_run.status IS 'RUNNING while it goes on; FINISHED, STOPPED by the member, CUT_SHORT by a limit, FAILED at the provider, or BROKEN_OFF by a server restart.';
COMMENT ON COLUMN ember_schema.agent_run.limits_reached IS 'The limits the run reached: TURNS, TIME or READING.';
COMMENT ON COLUMN ember_schema.agent_run.summary IS 'What the agent wrote at the end about what it covered and what it left out.';
COMMENT ON COLUMN ember_schema.agent_run.input_tokens IS 'The tokens sent to the model, as the provider reported them.';
COMMENT ON COLUMN ember_schema.agent_run.output_tokens IS 'The tokens the model wrote, as the provider reported them.';
COMMENT ON COLUMN ember_schema.agent_run.started_at IS 'When the run was started.';
COMMENT ON COLUMN ember_schema.agent_run.finished_at IS 'When the run ended; null while it goes on.';

CREATE TABLE ember_schema.agent_step
(
    id         SERIAL PRIMARY KEY,
    run_id     INT         NOT NULL REFERENCES ember_schema.agent_run (id) ON DELETE CASCADE,
    position   INT         NOT NULL,
    kind       TEXT        NOT NULL
        CHECK (kind IN ('THOUGHT', 'TOOL_CALL', 'TOOL_RESULT', 'PROPOSAL', 'PENDING_ACTION', 'ERROR')),
    tool       TEXT,
    details    JSONB       NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (run_id, position)
);

COMMENT ON TABLE ember_schema.agent_step IS
    'One step in the trace of an agent run, shown as a timeline on the run page while the run goes on.';
COMMENT ON COLUMN ember_schema.agent_step.run_id IS 'The run the step belongs to.';
COMMENT ON COLUMN ember_schema.agent_step.position IS 'Where the step stands in the run, counted from 1.';
COMMENT ON COLUMN ember_schema.agent_step.kind IS 'THOUGHT for text of the model, TOOL_CALL and TOOL_RESULT for a tool, PROPOSAL for something to review, PENDING_ACTION for a change waiting for confirmation, ERROR for a failure.';
COMMENT ON COLUMN ember_schema.agent_step.tool IS 'The tool the step belongs to; null for text and failures of the model.';
COMMENT ON COLUMN ember_schema.agent_step.details IS 'What the run page shows of the step: the arguments of a call, a summary of a result, a proposal. Never the full text a tool handed the model.';
COMMENT ON COLUMN ember_schema.agent_step.created_at IS 'When the step was recorded.';

CREATE TABLE ember_schema.agent_action
(
    run_id     INT         NOT NULL REFERENCES ember_schema.agent_run (id) ON DELETE CASCADE,
    position   INT         NOT NULL,
    tool       TEXT        NOT NULL,
    payload    JSONB       NOT NULL,
    state      TEXT        NOT NULL DEFAULT 'PENDING' CHECK (state IN ('PENDING', 'CONFIRMED', 'REJECTED')),
    result     JSONB,
    decided_at TIMESTAMPTZ,
    PRIMARY KEY (run_id, position)
);

COMMENT ON TABLE ember_schema.agent_action IS
    'A change a write tool of the agent asked for, such as creating a wiki article. It happens only once the member who started the run confirms it on the run page, possibly edited.';
COMMENT ON COLUMN ember_schema.agent_action.run_id IS 'The run the change was asked for in.';
COMMENT ON COLUMN ember_schema.agent_action.position IS 'The position of the step in the run''s trace that holds the change.';
COMMENT ON COLUMN ember_schema.agent_action.tool IS 'The tool that asked for the change, which decides how it is carried out.';
COMMENT ON COLUMN ember_schema.agent_action.payload IS 'The change as the agent asked for it, replaced by the member''s edit when it is confirmed.';
COMMENT ON COLUMN ember_schema.agent_action.state IS 'PENDING until the member decides; CONFIRMED once carried out, REJECTED when turned down.';
COMMENT ON COLUMN ember_schema.agent_action.result IS 'What carrying out the change produced, such as the id of the created article; null until confirmed.';
COMMENT ON COLUMN ember_schema.agent_action.decided_at IS 'When the member confirmed or rejected the change; null while it waits.';

CREATE TABLE ember_schema.agent_usage
(
    station_id    INT    NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    month         DATE   NOT NULL,
    toolset       TEXT   NOT NULL,
    member_id     INT    NOT NULL,
    runs          INT    NOT NULL DEFAULT 0,
    input_tokens  BIGINT NOT NULL DEFAULT 0,
    output_tokens BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (station_id, month, toolset, member_id)
);

COMMENT ON TABLE ember_schema.agent_usage IS
    'What the AI agent used at a station per month, kind of task and member, kept after the runs themselves are deleted, so a station sees what its agent use costs and where it comes from.';
COMMENT ON COLUMN ember_schema.agent_usage.toolset IS 'The kind of task the runs were, such as QUESTIONS or WIKI.';
COMMENT ON COLUMN ember_schema.agent_usage.member_id IS
    'The member who started the runs. Deliberately no foreign key: once the member is deleted the number points at nobody and the row stays, so the station''s sums stay.';
COMMENT ON COLUMN ember_schema.agent_usage.station_id IS 'The station the usage belongs to.';
COMMENT ON COLUMN ember_schema.agent_usage.month IS 'The first day of the month the usage falls in.';
COMMENT ON COLUMN ember_schema.agent_usage.runs IS 'How many runs were started in the month.';
COMMENT ON COLUMN ember_schema.agent_usage.input_tokens IS 'The tokens sent to models in the month.';
COMMENT ON COLUMN ember_schema.agent_usage.output_tokens IS 'The tokens models wrote in the month.';

INSERT INTO ember_schema.station_permission (name)
VALUES ('AI_AGENT_QUESTIONS')
ON CONFLICT (name) DO NOTHING;

-- A question the AI agent wrote keeps the wiki passages it rests on, so a person checking it sees where it comes from and the AI check reads them too.
CREATE TABLE ember_schema.quiz_question_source_ref
(
    id                  SERIAL PRIMARY KEY,
    question_id         INT  NOT NULL REFERENCES ember_schema.quiz_question (id) ON DELETE CASCADE,
    position            INT  NOT NULL,
    kb_file_id          INT REFERENCES ember_schema.kb_file (id) ON DELETE SET NULL,
    partner_station_uid UUID,
    partner_file_id     INT,
    document_title      TEXT NOT NULL,
    file_version        INT,
    station_name        TEXT,
    excerpt             TEXT NOT NULL,
    UNIQUE (question_id, position)
);

COMMENT ON TABLE ember_schema.quiz_question_source_ref IS
    'The wiki passages a question rests on, kept when a question the AI agent proposed is saved. A source whose document is deleted stays as its title and passage.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.question_id IS 'The question the source belongs to.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.position IS 'Where the source stands among the question''s sources, counted from 1.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.kb_file_id IS 'The station''s own wiki document; null for a partner''s document or once the document is deleted.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.partner_station_uid IS 'The partner station sharing the document; null for one of the station''s own.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.partner_file_id IS 'The document''s number at the partner station; null for one of the station''s own.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.document_title IS 'The document''s title when the question was written.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.file_version IS 'The document''s version when the question was written; null where none is known.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.station_name IS 'The name of the partner station sharing the document; null for one of the station''s own.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.excerpt IS 'The passage of the document the question rests on.';

-- An article the AI agent wrote carries a mark until a person edits it or marks it as checked.
ALTER TABLE ember_schema.kb_file
    ADD COLUMN IF NOT EXISTS ai_generated BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN ember_schema.kb_file.ai_generated IS
    'Whether the AI agent wrote or last changed the article and no person has edited it or marked it as checked since.';

CREATE TABLE ember_schema.agent_convention
(
    station_id   INT  NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    toolset      TEXT NOT NULL,
    document_ref TEXT NOT NULL,
    PRIMARY KEY (station_id, toolset)
);

COMMENT ON TABLE ember_schema.agent_convention IS
    'The wiki document a station preselects as the convention for a kind of agent task, holding its rules for such texts.';
COMMENT ON COLUMN ember_schema.agent_convention.station_id IS 'The station the default belongs to.';
COMMENT ON COLUMN ember_schema.agent_convention.toolset IS 'The kind of agent task the default is for.';
COMMENT ON COLUMN ember_schema.agent_convention.document_ref IS
    'The document as the agent names it: wiki:<id> for one of the station''s own, partner:<uuid>:<id> for a partner''s.';

INSERT INTO ember_schema.station_permission (name)
VALUES ('AI_AGENT_WIKI')
ON CONFLICT (name) DO NOTHING;

-- The station's AI key, provider, model and prompt get a permission of their own. Editing catalogs set them so
-- far; whoever could is given the new permission, so nothing changes until a station takes it apart.
INSERT INTO ember_schema.station_permission (name)
VALUES ('STATION_AI')
ON CONFLICT (name) DO NOTHING;

INSERT INTO ember_schema.station_user_type_permission (station_id, user_type, permission_id)
SELECT held.station_id, held.user_type, granted.id
FROM ember_schema.station_user_type_permission held
         JOIN ember_schema.station_permission holder ON holder.id = held.permission_id
         JOIN ember_schema.station_permission granted ON granted.name = 'STATION_AI'
WHERE holder.name IN ('TEST_CATALOG_EDIT', 'TEST_CONFIGURE', 'TEST_MANAGER')
ON CONFLICT DO NOTHING;

INSERT INTO ember_schema.member_group_permission (group_id, permission_id)
SELECT held.group_id, granted.id
FROM ember_schema.member_group_permission held
         JOIN ember_schema.station_permission holder ON holder.id = held.permission_id
         JOIN ember_schema.station_permission granted ON granted.name = 'STATION_AI'
WHERE holder.name IN ('TEST_CATALOG_EDIT', 'TEST_CONFIGURE', 'TEST_MANAGER')
ON CONFLICT DO NOTHING;

INSERT INTO ember_schema.station_member_permission (member_id, permission_id)
SELECT held.member_id, granted.id
FROM ember_schema.station_member_permission held
         JOIN ember_schema.station_permission holder ON holder.id = held.permission_id
         JOIN ember_schema.station_permission granted ON granted.name = 'STATION_AI'
WHERE holder.name IN ('TEST_CATALOG_EDIT', 'TEST_CONFIGURE', 'TEST_MANAGER')
ON CONFLICT DO NOTHING;
