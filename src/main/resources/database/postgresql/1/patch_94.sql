-- The id of a piece is unique within its inventory unless the inventory switches that off; the instance can
-- also require it across all stations. Ids are compared without case and surrounding spaces.

ALTER TABLE ember_schema.inventory
    ADD COLUMN unique_internal_ids BOOLEAN NOT NULL DEFAULT TRUE;

COMMENT ON COLUMN ember_schema.inventory.unique_internal_ids
    IS 'Whether no two pieces of this inventory may carry the same id, compared without case and surrounding spaces. Ids already taken twice stay until such a piece is saved, which then needs another id.';

CREATE INDEX idx_inventory_item_internal_id_key
    ON ember_schema.inventory_item (lower(btrim(internal_id)))
    WHERE internal_id IS NOT NULL AND btrim(internal_id) <> '';

-- A piece remembers the box it lay in before it was handed out, so a return can put it back there.

ALTER TABLE ember_schema.inventory_item
    ADD COLUMN last_container_id INTEGER NULL REFERENCES ember_schema.inventory_container (id) ON DELETE SET NULL;

CREATE INDEX idx_inventory_item_last_container ON ember_schema.inventory_item (last_container_id) WHERE last_container_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.inventory_item.last_container_id
    IS 'The box the piece lay in when it was last handed to a member, so taking it back can put it there again. Cleared once the piece is put into any box, when a take-back that offered it was answered no, and when that box is deleted.';

-- A field can be shown to partner stations in lending; it is not unless switched on.

ALTER TABLE ember_schema.inventory_field_definition
    ADD COLUMN shared_in_lending BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN ember_schema.inventory_field_definition.shared_in_lending
    IS 'Whether partner stations see the values of this field on the pieces and kinds they can borrow. Off by default, so internal notes stay internal; a field naming members is never shared.';
