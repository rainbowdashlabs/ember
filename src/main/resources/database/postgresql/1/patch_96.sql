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
