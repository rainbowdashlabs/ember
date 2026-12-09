-- Documents on an inventory, a kind of it or a single piece: files of the media library hung on one of them, such
-- as the manual of a pump, the data sheet of a kind or the test certificate of one ladder.

CREATE TABLE ember_schema.inventory_attachment
(
    id                SERIAL PRIMARY KEY,
    inventory_id      INTEGER     NULL REFERENCES ember_schema.inventory (id) ON DELETE CASCADE,
    art_id            INTEGER     NULL REFERENCES ember_schema.inventory_art (id) ON DELETE CASCADE,
    item_id           INTEGER     NULL REFERENCES ember_schema.inventory_item (id) ON DELETE CASCADE,
    file_id           INTEGER     NOT NULL REFERENCES ember_schema.station_file (id) ON DELETE RESTRICT,
    label             TEXT        NULL,
    internal          BOOLEAN     NOT NULL DEFAULT FALSE,
    shared_in_lending BOOLEAN     NOT NULL DEFAULT FALSE,
    sort_order        INTEGER     NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT inventory_attachment_one_owner CHECK (num_nonnulls(inventory_id, art_id, item_id) = 1),
    CONSTRAINT inventory_attachment_internal_stays CHECK (NOT (internal AND shared_in_lending))
);

CREATE INDEX idx_inventory_attachment_inventory ON ember_schema.inventory_attachment (inventory_id) WHERE inventory_id IS NOT NULL;
CREATE INDEX idx_inventory_attachment_art ON ember_schema.inventory_attachment (art_id) WHERE art_id IS NOT NULL;
CREATE INDEX idx_inventory_attachment_item ON ember_schema.inventory_attachment (item_id) WHERE item_id IS NOT NULL;
CREATE INDEX idx_inventory_attachment_file ON ember_schema.inventory_attachment (file_id);

COMMENT ON TABLE ember_schema.inventory_attachment IS
    'A file of the media library hung on an inventory, a kind of it or a single piece, with the label, the order and the visibility the owner gives it. Exactly one owner is set. The file lives in the library of the station that keeps the inventory.';
COMMENT ON COLUMN ember_schema.inventory_attachment.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.inventory_attachment.inventory_id IS 'The inventory the document belongs to as a whole, or NULL.';
COMMENT ON COLUMN ember_schema.inventory_attachment.art_id IS 'The kind the document belongs to, shown on every piece of the kind, or NULL.';
COMMENT ON COLUMN ember_schema.inventory_attachment.item_id IS 'The single piece the document belongs to, following it wherever it goes, or NULL.';
COMMENT ON COLUMN ember_schema.inventory_attachment.file_id IS 'The file of the media library. A file a document hands out cannot be deleted from the library.';
COMMENT ON COLUMN ember_schema.inventory_attachment.label IS 'The name the document is shown by, or NULL for the file name.';
COMMENT ON COLUMN ember_schema.inventory_attachment.internal IS 'Whether only those who edit the inventory see the document. A file handed out only internally is kept back at the library too.';
COMMENT ON COLUMN ember_schema.inventory_attachment.shared_in_lending IS 'Whether partner stations see the document of a kind or a piece they can borrow. Never set on an internal document.';
COMMENT ON COLUMN ember_schema.inventory_attachment.sort_order IS 'The order the owner put its documents in.';
COMMENT ON COLUMN ember_schema.inventory_attachment.created_at IS 'When the document was hung on its owner.';

-- A station or an association keeps named headers and footers once; its letter templates point at one
-- instead of carrying their own, so a change reaches every template that uses it.

CREATE TABLE ember_schema.letter_edge
(
    id         SERIAL PRIMARY KEY,
    station_id INTEGER     NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    cluster_id INTEGER     NULL REFERENCES ember_schema.cluster (id) ON DELETE CASCADE,
    part       TEXT        NOT NULL CHECK (part IN ('HEADER', 'FOOTER')),
    name       TEXT        NOT NULL,
    rows       JSONB       NOT NULL,
    font       TEXT        NULL,
    outer_mm   INTEGER     NULL,
    gap_mm     INTEGER     NULL,
    is_default BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT letter_edge_one_owner CHECK (num_nonnulls(station_id, cluster_id) = 1)
);

CREATE UNIQUE INDEX idx_letter_edge_name
    ON ember_schema.letter_edge (coalesce(station_id, 0), coalesce(cluster_id, 0), part, lower(name));
CREATE UNIQUE INDEX idx_letter_edge_default
    ON ember_schema.letter_edge (coalesce(station_id, 0), coalesce(cluster_id, 0), part)
    WHERE is_default;
CREATE INDEX idx_letter_edge_cluster ON ember_schema.letter_edge (cluster_id) WHERE cluster_id IS NOT NULL;

COMMENT ON TABLE ember_schema.letter_edge IS
    'A header or a footer a station or an association keeps once, in one of several named variants. A letter template points at one instead of carrying its own rows, and prints it as it stands when a document is generated.';
COMMENT ON COLUMN ember_schema.letter_edge.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.letter_edge.station_id IS 'The station that keeps the variant, or NULL for one of an association.';
COMMENT ON COLUMN ember_schema.letter_edge.cluster_id IS 'The association that keeps the variant, or NULL for one of a station. Its stations may use it in their own templates.';
COMMENT ON COLUMN ember_schema.letter_edge.part IS 'Where it prints: HEADER at the top of every page, FOOTER at the bottom.';
COMMENT ON COLUMN ember_schema.letter_edge.name IS 'What the variant is called, unique per owner and part without regard to case.';
COMMENT ON COLUMN ember_schema.letter_edge.rows IS 'The rows it prints, shaped like the header column of document_template_letter. Pictures come from the media library of the owning station, or of the association''s home station.';
COMMENT ON COLUMN ember_schema.letter_edge.font IS 'The family of uploaded fonts it prints in, or NULL for the default font, Liberation Sans.';
COMMENT ON COLUMN ember_schema.letter_edge.outer_mm IS 'The space between the variant and the paper''s edge in millimetres (the top margin of a header, the bottom margin of a footer), or NULL where each letter keeps its own.';
COMMENT ON COLUMN ember_schema.letter_edge.gap_mm IS 'The space between the variant and the letter''s text in millimetres, or NULL where each letter keeps its own.';
COMMENT ON COLUMN ember_schema.letter_edge.is_default IS 'Whether new templates of the owner start with this variant; at most one per owner and part.';
COMMENT ON COLUMN ember_schema.letter_edge.created_at IS 'When the variant was created.';
COMMENT ON COLUMN ember_schema.letter_edge.updated_at IS 'When the variant was last changed.';

ALTER TABLE ember_schema.document_template_letter
    ADD COLUMN header_edge_id INTEGER NULL REFERENCES ember_schema.letter_edge (id),
    ADD COLUMN footer_edge_id INTEGER NULL REFERENCES ember_schema.letter_edge (id);

CREATE INDEX idx_document_template_letter_header_edge
    ON ember_schema.document_template_letter (header_edge_id) WHERE header_edge_id IS NOT NULL;
CREATE INDEX idx_document_template_letter_footer_edge
    ON ember_schema.document_template_letter (footer_edge_id) WHERE footer_edge_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.document_template_letter.header_edge_id IS
    'The shared header the letter prints, or NULL where it prints its own header column. While set, the header column is empty and the variant''s font replaces headerFont of the page.';
COMMENT ON COLUMN ember_schema.document_template_letter.footer_edge_id IS
    'The shared footer the letter prints, or NULL where it prints its own footer column. While set, the footer column is empty and the variant''s font replaces footerFont of the page.';

-- A letter that stops pointing at a variant keeps the variant's rows and font as its own, so no template loses
-- its header or footer: when the variant is deleted, on its own or with its owner, and when a station leaves the
-- association whose variant its templates print.

CREATE OR REPLACE FUNCTION ember_schema.letter_edge_detach_letters(edge_id INTEGER, only_station_id INTEGER)
    RETURNS VOID AS
$$
DECLARE
    edge ember_schema.letter_edge%ROWTYPE;
BEGIN
    SELECT * INTO edge FROM ember_schema.letter_edge WHERE id = edge_id;
    IF NOT FOUND THEN
        RETURN;
    END IF;
    UPDATE ember_schema.document_template_letter l
    SET header         = edge.rows,
        header_edge_id = NULL,
        page           = CASE
                             WHEN edge.font IS NULL THEN l.page - 'headerFont'
                             ELSE jsonb_set(l.page, '{headerFont}', to_jsonb(edge.font)) END
    WHERE l.header_edge_id = edge_id
      AND (only_station_id IS NULL
           OR l.template_id IN (SELECT t.id FROM ember_schema.document_template t WHERE t.station_id = only_station_id));
    UPDATE ember_schema.document_template_letter l
    SET footer         = edge.rows,
        footer_edge_id = NULL,
        page           = CASE
                             WHEN edge.font IS NULL THEN l.page - 'footerFont'
                             ELSE jsonb_set(l.page, '{footerFont}', to_jsonb(edge.font)) END
    WHERE l.footer_edge_id = edge_id
      AND (only_station_id IS NULL
           OR l.template_id IN (SELECT t.id FROM ember_schema.document_template t WHERE t.station_id = only_station_id));
END;
$$ LANGUAGE plpgsql;

COMMENT ON FUNCTION ember_schema.letter_edge_detach_letters(INTEGER, INTEGER) IS
    'Copies the rows and the font of a header or footer variant into every letter that points at it, or only into the letters of templates of one station where only_station_id is set, and clears the pointer.';

CREATE OR REPLACE FUNCTION ember_schema.letter_edge_detach() RETURNS TRIGGER AS
$$
BEGIN
    PERFORM ember_schema.letter_edge_detach_letters(OLD.id, NULL);
    RETURN OLD;
END;
$$ LANGUAGE plpgsql;

COMMENT ON FUNCTION ember_schema.letter_edge_detach() IS
    'Leaves the rows and the font of a header or footer variant being deleted in every letter that points at it.';

CREATE TRIGGER letter_edge_detach
    BEFORE DELETE
    ON ember_schema.letter_edge
    FOR EACH ROW
EXECUTE FUNCTION ember_schema.letter_edge_detach();

ALTER TABLE ember_schema.document_generation
    ADD COLUMN IF NOT EXISTS signature_statements JSONB NULL;

COMMENT ON COLUMN ember_schema.document_generation.signature_statements IS
    'What the signers of the document confirm, by the name of the signature field, with the placeholders filled in as the document was drawn; only the fields whose template words a statement of its own. NULL for a document generated before statements were kept, whose signatures read them from the template.';

-- A station or an association keeps the page a new letter template of its own starts with.

CREATE TABLE IF NOT EXISTS ember_schema.letter_page_default
(
    id         SERIAL PRIMARY KEY,
    station_id INTEGER     NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    cluster_id INTEGER     NULL REFERENCES ember_schema.cluster (id) ON DELETE CASCADE,
    page       JSONB       NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT letter_page_default_one_owner CHECK (num_nonnulls(station_id, cluster_id) = 1)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_letter_page_default_owner
    ON ember_schema.letter_page_default (coalesce(station_id, 0), coalesce(cluster_id, 0));

COMMENT ON TABLE ember_schema.letter_page_default IS
    'The page a new letter template of a station or an association starts with: margins, the space to the header and footer, the text size and the fonts. An owner without a row starts with the fixed defaults. Templates already written are not touched by a change.';
COMMENT ON COLUMN ember_schema.letter_page_default.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.letter_page_default.station_id IS 'The station whose new templates start with the page, or NULL for an association.';
COMMENT ON COLUMN ember_schema.letter_page_default.cluster_id IS 'The association whose new templates start with the page, or NULL for a station.';
COMMENT ON COLUMN ember_schema.letter_page_default.page IS 'The page, shaped like the page column of document_template_letter. A font the owner no longer reaches is left out when a template starts with it.';
COMMENT ON COLUMN ember_schema.letter_page_default.updated_at IS 'When the page was last changed.';

-- An event category has managers: they create and run the events of that category and handle their sign-ups without the station-wide right to edit events.

ALTER TABLE ember_schema.event_category
    ADD COLUMN restriction_mode TEXT NOT NULL DEFAULT 'AND' CHECK (restriction_mode IN ('AND', 'OR'));

COMMENT ON COLUMN ember_schema.event_category.restriction_mode IS 'How the manager restrictions combine: AND or OR.';

CREATE TABLE ember_schema.event_category_restriction
(
    id          SERIAL PRIMARY KEY,
    category_id INT NOT NULL REFERENCES ember_schema.event_category (id) ON DELETE CASCADE,
    user_type   TEXT,
    group_id    INT REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id      INT REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    member_id   INT REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    CHECK (num_nonnulls(user_type, group_id, tag_id, member_id) = 1)
);

CREATE INDEX idx_event_category_restriction_category
    ON ember_schema.event_category_restriction (category_id);

COMMENT ON TABLE ember_schema.event_category_restriction IS
    'Who manages an event category: they create, change and cancel its events and handle their sign-ups without the station-wide right to edit events. Empty means nobody beyond the holders of that right.';
COMMENT ON COLUMN ember_schema.event_category_restriction.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.event_category_restriction.category_id IS 'The category the managers look after.';
COMMENT ON COLUMN ember_schema.event_category_restriction.user_type IS
    'Required user type. Exactly one of user_type/group_id/tag_id/member_id must be set.';
COMMENT ON COLUMN ember_schema.event_category_restriction.group_id IS 'Required group membership.';
COMMENT ON COLUMN ember_schema.event_category_restriction.tag_id IS 'Required tag.';
COMMENT ON COLUMN ember_schema.event_category_restriction.member_id IS
    'Specific member (always OR-connected, bypasses AND/OR mode).';

-- A quiz catalog holds the range of difficulty its questions are meant to lie in, which the AI receives whenever it writes or changes questions of it.

ALTER TABLE ember_schema.quiz_catalog
    ADD COLUMN ai_difficulty_min INTEGER NULL CHECK (ai_difficulty_min BETWEEN 1 AND 10),
    ADD COLUMN ai_difficulty_max INTEGER NULL CHECK (ai_difficulty_max BETWEEN 1 AND 10),
    ADD CONSTRAINT quiz_catalog_ai_difficulty_range CHECK ((ai_difficulty_min IS NULL) = (ai_difficulty_max IS NULL)
        AND (ai_difficulty_min IS NULL OR ai_difficulty_min <= ai_difficulty_max));

COMMENT ON COLUMN ember_schema.quiz_catalog.ai_difficulty_min IS
    'The easiest level the questions are meant to have, from 1 (close to general knowledge) to 10 (an expert with five years of experience), as the AI is told when it writes or changes questions of the catalog. NULL when nothing is given, together with the hardest level.';
COMMENT ON COLUMN ember_schema.quiz_catalog.ai_difficulty_max IS
    'The hardest level the questions are meant to have, 1 to 10, at least the easiest level; equal to it for a catalog of one level. NULL when nothing is given, together with the easiest level.';

-- A note on a quiz question holds who wrote it: a member while training, or the AI when it checked the question.

ALTER TABLE ember_schema.quiz_question_report
    ADD COLUMN source TEXT NOT NULL DEFAULT 'MEMBER' CHECK (source IN ('MEMBER', 'AI'));

COMMENT ON COLUMN ember_schema.quiz_question_report.source IS
    'Who wrote the note: MEMBER for a member while training, AI for a finding of an AI check of the question. A new check replaces the open AI notes of its question.';

-- A quiz question holds how hard it is, rated by the AI or set by a person, on the scale of the catalog difficulty.

ALTER TABLE ember_schema.quiz_question
    ADD COLUMN difficulty INTEGER NULL CHECK (difficulty BETWEEN 1 AND 10);

COMMENT ON COLUMN ember_schema.quiz_question.difficulty IS
    'How hard the question is, from 1 (close to general knowledge) to 10 (an expert with five years of experience), as an AI rated it or a person set it. NULL when it is not rated.';

-- What a member has shown they know of the quiz questions they train on, one row per member and question, in the
-- boxes of a learning card box: a question answered right climbs a box and comes back later, one answered wrong
-- falls back to the first box.

CREATE TABLE ember_schema.quiz_training_progress
(
    member_id        INTEGER     NOT NULL REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    question_id      INTEGER     NOT NULL REFERENCES ember_schema.quiz_question (id) ON DELETE CASCADE,
    box              INTEGER     NOT NULL DEFAULT 1 CHECK (box BETWEEN 1 AND 5),
    right_count      INTEGER     NOT NULL DEFAULT 0,
    partly_count     INTEGER     NOT NULL DEFAULT 0,
    wrong_count      INTEGER     NOT NULL DEFAULT 0,
    last_answered_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    due_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (member_id, question_id)
);

CREATE INDEX idx_quiz_training_progress_question ON ember_schema.quiz_training_progress (question_id);

COMMENT ON TABLE ember_schema.quiz_training_progress IS
    'What a member has shown they know of a quiz question while training, in the boxes of a learning card box. Only the member sees it; the question statistics count it without names.';
COMMENT ON COLUMN ember_schema.quiz_training_progress.member_id IS 'The member who trains.';
COMMENT ON COLUMN ember_schema.quiz_training_progress.question_id IS 'The question trained on.';
COMMENT ON COLUMN ember_schema.quiz_training_progress.box IS 'The box the question is in, 1 for not known yet to 5 for well known.';
COMMENT ON COLUMN ember_schema.quiz_training_progress.right_count IS 'How often the member answered the question right.';
COMMENT ON COLUMN ember_schema.quiz_training_progress.partly_count IS 'How often the member answered the question partly right.';
COMMENT ON COLUMN ember_schema.quiz_training_progress.wrong_count IS 'How often the member answered the question wrong.';
COMMENT ON COLUMN ember_schema.quiz_training_progress.last_answered_at IS 'When the member last answered the question.';
COMMENT ON COLUMN ember_schema.quiz_training_progress.due_at IS 'From when the question is due again, set by its box.';

-- A quiz question explains why its answer is right, shown only once it is answered.

ALTER TABLE ember_schema.quiz_question
    ADD COLUMN explanation TEXT NOT NULL DEFAULT '';

COMMENT ON COLUMN ember_schema.quiz_question.explanation IS
    'Why the answer of the question is right, shown in training, in the teaser and in the test review once the question is answered. Empty when the question has none.';

-- A quiz question records when what it asks last changed, so its statistics count only answers to that content.

ALTER TABLE ember_schema.quiz_question
    ADD COLUMN content_changed_at TIMESTAMPTZ NULL;

UPDATE ember_schema.quiz_question
SET content_changed_at = created_at;

ALTER TABLE ember_schema.quiz_question
    ALTER COLUMN content_changed_at SET NOT NULL,
    ALTER COLUMN content_changed_at SET DEFAULT now();

COMMENT ON COLUMN ember_schema.quiz_question.content_changed_at IS
    'When the text, the answers, the type or the picture of the question last changed. Its statistics count only test answers handed in and training answers given since. Points and category do not count as content.';

-- A question source of a test section can draw only questions of a range of difficulty.

ALTER TABLE ember_schema.quiz_test_section_source
    ADD COLUMN min_difficulty INTEGER NULL CHECK (min_difficulty BETWEEN 1 AND 10),
    ADD COLUMN max_difficulty INTEGER NULL CHECK (max_difficulty BETWEEN 1 AND 10),
    ADD CONSTRAINT quiz_test_section_source_difficulty_range
        CHECK (min_difficulty IS NULL OR max_difficulty IS NULL OR min_difficulty <= max_difficulty);

COMMENT ON COLUMN ember_schema.quiz_test_section_source.min_difficulty IS
    'The lowest difficulty, 1 to 10, of the questions the source draws. NULL for no lower bound. With a bound set, questions without a difficulty are not drawn.';
COMMENT ON COLUMN ember_schema.quiz_test_section_source.max_difficulty IS
    'The highest difficulty, 1 to 10, of the questions the source draws. NULL for no upper bound. With a bound set, questions without a difficulty are not drawn.';

-- An AI can propose points for a free test answer; a person decides whether they count.

ALTER TABLE ember_schema.quiz_test_answer
    ADD COLUMN ai_points NUMERIC NULL,
    ADD COLUMN ai_reason TEXT NULL,
    ADD COLUMN ai_beyond_samples BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN ai_proposed_at TIMESTAMPTZ NULL,
    ADD COLUMN ai_parts JSONB NULL;

COMMENT ON COLUMN ember_schema.quiz_test_answer.ai_points IS
    'The points an AI proposed for the answer. They count only once a person takes them into the points. NULL without a proposal, and dropped when the answer changes.';
COMMENT ON COLUMN ember_schema.quiz_test_answer.ai_reason IS
    'The one sentence the AI gave for its proposal. NULL without a proposal.';
COMMENT ON COLUMN ember_schema.quiz_test_answer.ai_beyond_samples IS
    'Whether the AI found the answer right in substance though it is not among the sample answers, so a person can add it to them.';
COMMENT ON COLUMN ember_schema.quiz_test_answer.ai_proposed_at IS
    'When the AI made its proposal. NULL without a proposal.';
COMMENT ON COLUMN ember_schema.quiz_test_answer.ai_parts IS
    'For a gap text or an enumeration, which parts of the answer the AI found right: an array of true and false, by gap or by filled field. NULL without such a proposal, and dropped when the answer changes.';

-- Matching and ordering questions that set no points per correct part fell back to half a point per part while
-- keeping the points they were written with, so even a fully right answer earned only half of them. They now carry
-- the points per part their own points give, so every part right earns all of them again.
UPDATE ember_schema.quiz_question
SET config = jsonb_set(
        config,
        '{pointsPerCorrect}',
        to_jsonb(ROUND(points / jsonb_array_length(config -> CASE question_type WHEN 'CONNECT' THEN 'pairs' ELSE 'items' END), 4)))
WHERE question_type IN ('CONNECT', 'ORDERING')
  AND COALESCE((config ->> 'pointsPerCorrect')::NUMERIC, 0) <= 0
  AND points > 0
  AND jsonb_typeof(config -> CASE question_type WHEN 'CONNECT' THEN 'pairs' ELSE 'items' END) = 'array'
  AND jsonb_array_length(config -> CASE question_type WHEN 'CONNECT' THEN 'pairs' ELSE 'items' END) > 0;

-- An enumeration that expects fewer items than it accepts earned points for every accepted answer, more than a
-- member can reach by naming the expected number. Its automatic points now count the expected items only.
UPDATE ember_schema.quiz_question
SET points = (config ->> 'requiredCount')::INTEGER
                 * CASE WHEN COALESCE((config ->> 'pointsPerCorrect')::NUMERIC, 0) > 0
                            THEN (config ->> 'pointsPerCorrect')::NUMERIC
                        ELSE 0.5 END
WHERE question_type = 'ENUMERATION'
  AND auto_points
  AND jsonb_typeof(config -> 'answers') = 'array'
  AND COALESCE((config ->> 'requiredCount')::INTEGER, 0) > 0
  AND (config ->> 'requiredCount')::INTEGER < jsonb_array_length(config -> 'answers');

-- An enumeration without an expected number expected every accepted answer. It now states that number, which gives
-- the fields a member fills.
UPDATE ember_schema.quiz_question
SET config = jsonb_set(config, '{requiredCount}', to_jsonb(jsonb_array_length(config -> 'answers')))
WHERE question_type = 'ENUMERATION'
  AND jsonb_typeof(config -> 'answers') = 'array'
  AND COALESCE((config ->> 'requiredCount')::INTEGER, 0) <= 0;

-- An enumeration whose order counts graded each item only on its own place. Its items now count in any order, and
-- naming all of them in their order adds one point on top, which its automatic points include.
UPDATE ember_schema.quiz_question
SET config = jsonb_set(config, '{orderPoints}', '1'::jsonb),
    points = CASE WHEN auto_points THEN points + 1 ELSE points END
WHERE question_type = 'ENUMERATION'
  AND (config ->> 'orderedRequired')::BOOLEAN IS TRUE
  AND COALESCE((config ->> 'orderPoints')::NUMERIC, 0) <= 0;

-- Questions graded part by part always take their points from their parts. A question whose points were set by hand
-- keeps its total: its points per part become that total, less the points for the order, spread over its parts.
WITH parts AS (SELECT id,
                      CASE question_type
                          WHEN 'MULTIPLE_CHOICE' THEN (SELECT COUNT(*)
                                                       FROM jsonb_array_elements(
                                                                    CASE WHEN jsonb_typeof(config -> 'options') = 'array'
                                                                             THEN config -> 'options'
                                                                         ELSE '[]'::jsonb END) option
                                                       WHERE (option ->> 'correct')::BOOLEAN IS TRUE)
                          WHEN 'FILL_IN_THE_BLANK' THEN jsonb_array_length(
                                  CASE WHEN jsonb_typeof(config -> 'answers') = 'array' THEN config -> 'answers' ELSE '[]'::jsonb END)
                          WHEN 'CONNECT' THEN jsonb_array_length(
                                  CASE WHEN jsonb_typeof(config -> 'pairs') = 'array' THEN config -> 'pairs' ELSE '[]'::jsonb END)
                          WHEN 'IMAGE_LABEL' THEN jsonb_array_length(
                                  CASE WHEN jsonb_typeof(config -> 'places') = 'array' THEN config -> 'places' ELSE '[]'::jsonb END)
                          WHEN 'ENUMERATION' THEN LEAST(
                                  COALESCE((config ->> 'requiredCount')::INTEGER, 0),
                                  jsonb_array_length(
                                          CASE WHEN jsonb_typeof(config -> 'answers') = 'array' THEN config -> 'answers' ELSE '[]'::jsonb END))
                          ELSE jsonb_array_length(
                                  CASE WHEN jsonb_typeof(config -> 'items') = 'array' THEN config -> 'items' ELSE '[]'::jsonb END)
                          END AS count,
                      CASE WHEN question_type = 'ENUMERATION' AND (config ->> 'orderedRequired')::BOOLEAN IS TRUE
                               THEN COALESCE((config ->> 'orderPoints')::NUMERIC, 1)
                           ELSE 0 END AS bonus
               FROM ember_schema.quiz_question
               WHERE NOT auto_points
                 AND question_type IN ('MULTIPLE_CHOICE', 'FILL_IN_THE_BLANK', 'CONNECT', 'ORDERING', 'ENUMERATION',
                                       'IMAGE_LABEL', 'IMAGE_MATCH'))
UPDATE ember_schema.quiz_question question
SET config      = CASE WHEN parts.count > 0 AND question.points > parts.bonus
                           THEN jsonb_set(question.config, '{pointsPerCorrect}',
                                          to_jsonb(ROUND((question.points - parts.bonus) / parts.count, 4)))
                       ELSE question.config END,
    auto_points = TRUE
FROM parts
WHERE question.id = parts.id;
