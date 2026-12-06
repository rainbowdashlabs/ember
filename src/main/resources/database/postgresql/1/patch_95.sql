-- Every quiz question records where it comes from: written by a person, or written by an AI and checked or not.
-- Nothing recorded this before, so every question that exists counts as written by a person.

ALTER TABLE ember_schema.quiz_question
    ADD COLUMN source TEXT NOT NULL DEFAULT 'HUMAN'
        CONSTRAINT quiz_question_source_check CHECK (source IN ('HUMAN', 'AI_GENERATED', 'AI_GENERATED_VERIFIED'));

COMMENT ON COLUMN ember_schema.quiz_question.source
    IS 'Where the question comes from: HUMAN when a person wrote it, AI_GENERATED when an AI wrote or rewrote it and nobody has checked it yet, AI_GENERATED_VERIFIED once a person checked it. An AI question never becomes HUMAN; a HUMAN question becomes AI_GENERATED when an AI rewrites it.';
