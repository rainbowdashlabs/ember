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
