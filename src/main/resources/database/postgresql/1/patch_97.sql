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
