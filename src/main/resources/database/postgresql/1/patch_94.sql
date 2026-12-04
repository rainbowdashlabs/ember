-- The id of a piece is unique within its inventory unless the inventory switches that off; the instance can
-- also require it across all stations. Ids are compared without case and surrounding spaces.

ALTER TABLE ember_schema.inventory
    ADD COLUMN unique_internal_ids BOOLEAN NOT NULL DEFAULT TRUE;

COMMENT ON COLUMN ember_schema.inventory.unique_internal_ids
    IS 'Whether no two pieces of this inventory may carry the same id, compared without case and surrounding spaces. Ids already taken twice stay as they are; only a new or changed id is checked.';

CREATE INDEX idx_inventory_item_internal_id_key
    ON ember_schema.inventory_item (lower(btrim(internal_id)))
    WHERE internal_id IS NOT NULL AND btrim(internal_id) <> '';
