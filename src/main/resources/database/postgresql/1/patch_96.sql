-- A question source of a test section can draw from several categories of its catalog instead of one.

CREATE TABLE ember_schema.quiz_test_section_source_category
(
    source_id   INTEGER NOT NULL REFERENCES ember_schema.quiz_test_section_source (id) ON DELETE CASCADE,
    category_id INTEGER NOT NULL REFERENCES ember_schema.quiz_category (id) ON DELETE CASCADE,
    PRIMARY KEY (source_id, category_id)
);

CREATE INDEX idx_quiz_test_section_source_category_category
    ON ember_schema.quiz_test_section_source_category (category_id);

COMMENT ON TABLE ember_schema.quiz_test_section_source_category
    IS 'The categories a question source of a test section draws from. A source without any draws from its whole catalog.';
COMMENT ON COLUMN ember_schema.quiz_test_section_source_category.source_id IS 'References the question source.';
COMMENT ON COLUMN ember_schema.quiz_test_section_source_category.category_id IS 'References a category the source draws from.';

INSERT INTO ember_schema.quiz_test_section_source_category (source_id, category_id)
SELECT id, category_id
FROM ember_schema.quiz_test_section_source
WHERE category_id IS NOT NULL;

ALTER TABLE ember_schema.quiz_test_section_source
    DROP COLUMN category_id;

-- A test can be opened by a link that people without a login use to pick their name and take it on their phone.
-- Such an attempt is bound to that phone by a token of its own, of which only the hash is kept.
-- Every digital attempt counts how often its page went to the background while it ran.

ALTER TABLE ember_schema.quiz_test
    ADD COLUMN link_token TEXT;

CREATE UNIQUE INDEX uq_quiz_test_link_token
    ON ember_schema.quiz_test (link_token)
    WHERE link_token IS NOT NULL;

COMMENT ON COLUMN ember_schema.quiz_test.link_token
    IS 'The random token of the link the test is taken by without a login. NULL while the test has no such link; a new token ends the old link.';

ALTER TABLE ember_schema.quiz_test_attempt
    ADD COLUMN link_token_hash  CHAR(64),
    ADD COLUMN background_count INTEGER NOT NULL DEFAULT 0;

CREATE UNIQUE INDEX uq_quiz_test_attempt_link_token_hash
    ON ember_schema.quiz_test_attempt (link_token_hash)
    WHERE link_token_hash IS NOT NULL;

COMMENT ON COLUMN ember_schema.quiz_test_attempt.link_token_hash
    IS 'SHA-256 hex of the token the phone holds that took the attempt by link. NULL for an attempt not bound to a phone; cleared to let another phone take it over.';
COMMENT ON COLUMN ember_schema.quiz_test_attempt.background_count
    IS 'How often the page of the running attempt went to the background.';
