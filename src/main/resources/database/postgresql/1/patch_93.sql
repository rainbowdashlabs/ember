-- An account can let member managers of other stations find it by name.

ALTER TABLE ember_schema.account_preference
    ADD COLUMN findable_by_name BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN ember_schema.account_preference.findable_by_name
    IS 'Whether member managers of any station of this instance may find the account by its name to invite it. Without it, only managers who share a station or an association with the account find it.';

COMMENT ON TABLE ember_schema.account_preference
    IS 'An account''s own choices that follow it to every device: how the app is laid out and whether it can be found by name. A row exists once the account changed something; an account without one has the defaults.';

-- A member manager can ask an account to link that they found by its name rather than its address.

ALTER TABLE ember_schema.account_link_request
    DROP CONSTRAINT IF EXISTS account_link_request_origin_check,
    ADD CONSTRAINT account_link_request_origin_check
        CHECK (origin IN ('IMPORT', 'INVITE', 'NAME_INVITE', 'ASSOCIATION_INVITE')),
    DROP CONSTRAINT IF EXISTS account_link_request_owner,
    ADD CONSTRAINT account_link_request_owner CHECK (
        (station_id IS NOT NULL AND station_member_id IS NOT NULL
            AND cluster_id IS NULL AND user_type IS NULL AND address IS NULL
            AND origin IN ('IMPORT', 'INVITE', 'NAME_INVITE'))
        OR
        (station_id IS NULL AND station_member_id IS NULL AND created_by IS NULL
            AND cluster_id IS NOT NULL AND user_type IS NOT NULL AND address IS NOT NULL
            AND origin = 'ASSOCIATION_INVITE'));

COMMENT ON COLUMN ember_schema.account_link_request.origin IS
    'How the request came about: IMPORT when a station import found the account by its address, INVITE when a member manager of a station invited that address, NAME_INVITE when a member manager of a station found the account by its name, ASSOCIATION_INVITE when an association administrator added that address to the association.';
COMMENT ON CONSTRAINT account_link_request_owner ON ember_schema.account_link_request IS
    'A request belongs to exactly one asker: a station member (station and member set, origin IMPORT, INVITE or NAME_INVITE) or an association role (association, role and address set, origin ASSOCIATION_INVITE).';

-- An inventory and a kind can carry a picture; a piece shows its own, otherwise its kind's, otherwise its inventory's.

ALTER TABLE ember_schema.inventory
    ADD COLUMN picture_key TEXT;

ALTER TABLE ember_schema.inventory_art
    ADD COLUMN picture_key TEXT;

COMMENT ON COLUMN ember_schema.inventory.picture_key
    IS 'Storage key of the inventory''s picture in the inventory pictures category, or NULL for none. Every upload gets a new key, so a cached old picture is never served for a new one.';

COMMENT ON COLUMN ember_schema.inventory_art.picture_key
    IS 'Storage key of the kind''s picture in the inventory pictures category, or NULL for none. A piece of the kind shows this picture before its inventory''s. Every upload gets a new key.';

-- A procurement in a mixed inventory records whose piece it brings, the station's or the association's.

ALTER TABLE ember_schema.equipment_procurement
    ADD COLUMN owner_kind TEXT CHECK (owner_kind IN ('STATION', 'CLUSTER'));

COMMENT ON COLUMN ember_schema.equipment_procurement.owner_kind
    IS 'Who owns the piece the procurement brings, for a mixed inventory only: STATION for the station, CLUSTER for the association above it. Null for an inventory whose type already settles the owner, and for orders placed before the choice existed.';

-- A station can hold calendar subscriptions of its own for shared calendars, each showing the
-- appointments up to a chosen visibility, and any of them, like a member's personal feed, can leave
-- out chosen categories.

CREATE TABLE ember_schema.station_calendar_feed
(
    id         SERIAL PRIMARY KEY,
    station_id INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    name       TEXT        NOT NULL,
    token      TEXT        NOT NULL UNIQUE,
    level      TEXT        NOT NULL CHECK (level IN ('PUBLIC', 'MEMBERS', 'ALL')),
    created_by INTEGER     REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    polled_at  TIMESTAMPTZ
);

CREATE INDEX idx_station_calendar_feed_station ON ember_schema.station_calendar_feed (station_id);

COMMENT ON TABLE ember_schema.station_calendar_feed IS
    'A calendar subscription of the station for a shared calendar, such as a screen in the station or the calendar of the command staff. It belongs to no member, carries no sign-up state and shows every appointment up to its level.';
COMMENT ON COLUMN ember_schema.station_calendar_feed.id IS 'Identifies the feed.';
COMMENT ON COLUMN ember_schema.station_calendar_feed.station_id IS 'References the station whose appointments the feed shows.';
COMMENT ON COLUMN ember_schema.station_calendar_feed.name IS 'The feed''s name, shown in the station''s list and as the calendar name.';
COMMENT ON COLUMN ember_schema.station_calendar_feed.token IS 'Unique access token in the feed address (32-byte SecureRandom, URL-safe Base64). Renewing it ends the old address.';
COMMENT ON COLUMN ember_schema.station_calendar_feed.level IS 'Up to which visibility the feed shows appointments: PUBLIC as the public calendar, MEMBERS every unrestricted appointment, ALL also the restricted ones.';
COMMENT ON COLUMN ember_schema.station_calendar_feed.created_by IS 'References the member who created the feed, NULL once that member is gone.';
COMMENT ON COLUMN ember_schema.station_calendar_feed.created_at IS 'When the feed was created.';
COMMENT ON COLUMN ember_schema.station_calendar_feed.polled_at IS 'When a calendar last fetched the feed, NULL while nothing has.';

CREATE TABLE ember_schema.station_calendar_feed_hidden_category
(
    feed_id     INTEGER NOT NULL REFERENCES ember_schema.station_calendar_feed (id) ON DELETE CASCADE,
    category_id INTEGER NOT NULL REFERENCES ember_schema.event_category (id) ON DELETE CASCADE,
    PRIMARY KEY (feed_id, category_id)
);

COMMENT ON TABLE ember_schema.station_calendar_feed_hidden_category IS
    'The categories a station calendar feed leaves out. Appointments of every other category and those without a category stay in the feed.';
COMMENT ON COLUMN ember_schema.station_calendar_feed_hidden_category.feed_id IS 'References the station calendar feed.';
COMMENT ON COLUMN ember_schema.station_calendar_feed_hidden_category.category_id IS 'References the event category the feed leaves out.';

CREATE TABLE ember_schema.user_feed_hidden_category
(
    member_id   INTEGER NOT NULL REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    category_id INTEGER NOT NULL REFERENCES ember_schema.event_category (id) ON DELETE CASCADE,
    PRIMARY KEY (member_id, category_id)
);

COMMENT ON TABLE ember_schema.user_feed_hidden_category IS
    'The categories a member''s personal calendar feed leaves out. Keyed by member rather than by token, so renewing the address keeps the choice. Appointments the member or a member in their care signed up for stay in the feed whatever their category.';
COMMENT ON COLUMN ember_schema.user_feed_hidden_category.member_id IS 'References the station member whose personal feed leaves the category out.';
COMMENT ON COLUMN ember_schema.user_feed_hidden_category.category_id IS 'References the event category the feed leaves out.';

INSERT INTO ember_schema.station_permission (name)
VALUES ('EVENT_CALENDAR_FEEDS')
ON CONFLICT (name) DO NOTHING;

-- Partner stations read a description of what they borrow: of an inventory, of each kind, and of a
-- single piece where every piece is a different thing. A piece can also carry a photo of its own.

ALTER TABLE ember_schema.inventory
    ADD COLUMN description TEXT NOT NULL DEFAULT '';

ALTER TABLE ember_schema.inventory_art
    ADD COLUMN description TEXT NOT NULL DEFAULT '';

ALTER TABLE ember_schema.inventory_item
    ADD COLUMN description TEXT NOT NULL DEFAULT '',
    ADD COLUMN picture_key TEXT NULL;

COMMENT ON COLUMN ember_schema.inventory.description IS 'What partner stations read about the inventory before they borrow from it, in Markdown; empty when nobody wrote one.';
COMMENT ON COLUMN ember_schema.inventory_art.description IS 'What partner stations read about the kind, in Markdown; empty when nobody wrote one. The note stays internal.';
COMMENT ON COLUMN ember_schema.inventory_item.description IS 'What partner stations read about this one piece, in Markdown; empty when nobody wrote one.';
COMMENT ON COLUMN ember_schema.inventory_item.picture_key IS 'Storage key of the piece''s own photo, shown before its kind''s and its inventory''s; null for none.';

-- A piece can be marked damaged. A damaged piece is not handed out, lent or offered until it is marked
-- repaired, and the station lists its damaged pieces in one place.

ALTER TABLE ember_schema.inventory_item
    ADD COLUMN defect_at   TIMESTAMP NULL,
    ADD COLUMN defect_note TEXT      NULL,
    ADD COLUMN defect_by   INTEGER   NULL REFERENCES ember_schema.station_member (id) ON DELETE SET NULL;

COMMENT ON COLUMN ember_schema.inventory_item.defect_at IS 'When the piece was marked damaged; null while it is in order. A damaged piece is left out of hand-out and lending until it is marked repaired.';
COMMENT ON COLUMN ember_schema.inventory_item.defect_note IS 'What was written about the damage; null when nothing was.';
COMMENT ON COLUMN ember_schema.inventory_item.defect_by IS 'The member who marked the piece damaged; null once that member is gone or where nobody of the station did.';

-- A station collects what it wants to borrow from its partners in one cart, shared by everybody who may
-- ask for gear there, and sends it as one request per lending station.

CREATE TABLE ember_schema.lending_cart
(
    station_id INTEGER     PRIMARY KEY REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    date_from  DATE,
    date_to    DATE,
    occasion   TEXT        NOT NULL DEFAULT '',
    note       TEXT        NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    sending_at TIMESTAMPTZ,
    CONSTRAINT lending_cart_days CHECK (date_to IS NULL OR (date_from IS NOT NULL AND date_to >= date_from))
);

COMMENT ON TABLE ember_schema.lending_cart IS
    'The one cart of a station for gear it wants to borrow from partner stations. Every member who may ask for gear works on the same cart; sending it opens one request per lending station and empties it.';
COMMENT ON COLUMN ember_schema.lending_cart.station_id IS 'References the borrowing station the cart belongs to.';
COMMENT ON COLUMN ember_schema.lending_cart.date_from IS 'The first day the gear is wanted, NULL while none is chosen.';
COMMENT ON COLUMN ember_schema.lending_cart.date_to IS 'The last day the gear is wanted, NULL for a single day or while none is chosen.';
COMMENT ON COLUMN ember_schema.lending_cart.occasion IS 'What the gear is wanted for, shown to the lending stations with each request; empty when nobody wrote it.';
COMMENT ON COLUMN ember_schema.lending_cart.note IS 'A note sent to every lending station as the first message of its request; empty when nobody wrote one.';
COMMENT ON COLUMN ember_schema.lending_cart.updated_at IS 'When the cart or one of its lines last changed.';
COMMENT ON COLUMN ember_schema.lending_cart.sending_at IS 'When somebody started sending the cart, NULL while nobody is. Another sending waits until that one is done, or until it is so old it can only have been cut off.';

CREATE TABLE ember_schema.lending_cart_line
(
    id                  SERIAL PRIMARY KEY,
    station_id          INTEGER     NOT NULL REFERENCES ember_schema.lending_cart (station_id) ON DELETE CASCADE,
    lending_station_uid UUID        NOT NULL,
    inventory_id        INTEGER     NOT NULL,
    art_id              INTEGER,
    item_id             INTEGER,
    quantity            INTEGER     NOT NULL CHECK (quantity > 0),
    inventory_name      TEXT        NOT NULL DEFAULT '',
    line_name           TEXT        NOT NULL DEFAULT '',
    picture_key         TEXT,
    set_id              INTEGER,
    added_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT lending_cart_line_one_target CHECK (num_nonnulls(art_id, item_id, set_id) <= 1),
    CONSTRAINT lending_cart_line_piece_once CHECK (item_id IS NULL OR quantity = 1),
    CONSTRAINT lending_cart_line_unique UNIQUE NULLS NOT DISTINCT (station_id, lending_station_uid, inventory_id, art_id, item_id, set_id)
);

COMMENT ON TABLE ember_schema.lending_cart_line IS
    'One thing in a station''s cart: a count of a partner''s inventory or of one of its kinds, or one single piece. The ids are the lending station''s own and are not references here, since that station may run on another instance.';
COMMENT ON COLUMN ember_schema.lending_cart_line.id IS 'Identifies the line.';
COMMENT ON COLUMN ember_schema.lending_cart_line.station_id IS 'References the cart, and so the borrowing station, the line belongs to.';
COMMENT ON COLUMN ember_schema.lending_cart_line.lending_station_uid IS 'The identity of the partner station the gear is borrowed from.';
COMMENT ON COLUMN ember_schema.lending_cart_line.inventory_id IS 'The inventory at the lending station the line draws from, by that station''s id.';
COMMENT ON COLUMN ember_schema.lending_cart_line.art_id IS 'The kind at the lending station the line counts, by that station''s id; NULL for a count of the whole inventory or a single piece.';
COMMENT ON COLUMN ember_schema.lending_cart_line.item_id IS 'The single piece at the lending station the line names, by that station''s id; NULL for a count.';
COMMENT ON COLUMN ember_schema.lending_cart_line.quantity IS 'How many are wanted; always 1 for a single piece.';
COMMENT ON COLUMN ember_schema.lending_cart_line.inventory_name IS 'The inventory''s name as last shown by the lending station, for showing the cart without asking it.';
COMMENT ON COLUMN ember_schema.lending_cart_line.line_name IS 'The kind''s or the piece''s name as last shown by the lending station; empty for a count of the whole inventory.';
COMMENT ON COLUMN ember_schema.lending_cart_line.picture_key IS 'The key of the photo the lending station last showed for the line, to ask for through this instance; NULL for none.';
COMMENT ON COLUMN ember_schema.lending_cart_line.set_id IS 'The lending station''s set the line asks for whole, in its own ids; null for a kind, a piece or the copies of an inventory. Sending turns it into the lines of its parts.';
COMMENT ON COLUMN ember_schema.lending_cart_line.added_at IS 'When the line was first put in the cart.';

-- Every lending request has a last day, never before its first; a request written without one, or with one
-- before its first, was asked for its first day only.

UPDATE ember_schema.federation_lending_request
SET requested_date_to = requested_date_from
WHERE requested_date_to IS NULL
   OR requested_date_to < requested_date_from;

ALTER TABLE ember_schema.federation_lending_request
    ALTER COLUMN requested_date_to SET NOT NULL,
    ADD CONSTRAINT federation_lending_request_days CHECK (requested_date_to >= requested_date_from);

COMMENT ON COLUMN ember_schema.federation_lending_request.requested_date_to IS 'The last day the gear is wanted, the first day itself for a request of one day.';

-- A lending station reminds a borrowing station of gear past its last day once on its own.

ALTER TABLE ember_schema.federation_lending_request
    ADD COLUMN reminded_at TIMESTAMPTZ;

UPDATE ember_schema.federation_lending_request
SET reminded_at = now()
WHERE status = 'LENT'
  AND requested_date_to < current_date;

COMMENT ON COLUMN ember_schema.federation_lending_request.reminded_at IS 'When the borrowing station was last reminded of gear past its last day, NULL while it was not. The reminder sent on its own the day after the last day goes once; a manager can remind again by hand.';

-- A borrowing station keeps what it asked for in the lending station's own ids, so a request to a station
-- on another instance can be borrowed again.

ALTER TABLE ember_schema.federation_lending_request_item
    ADD COLUMN offered_inventory_id INTEGER,
    ADD COLUMN offered_art_id       INTEGER,
    ADD COLUMN offered_item_id      INTEGER;

COMMENT ON COLUMN ember_schema.federation_lending_request_item.offered_inventory_id IS 'The inventory the borrowing station asked for, by the lending station''s id; not a reference, since that station may run on another instance. NULL on lines written before it was kept.';
COMMENT ON COLUMN ember_schema.federation_lending_request_item.offered_art_id IS 'The kind the borrowing station asked for, by the lending station''s id; NULL for none or on lines written before it was kept.';
COMMENT ON COLUMN ember_schema.federation_lending_request_item.offered_item_id IS 'The single piece the borrowing station asked for, by the lending station''s id; NULL for none or on lines written before it was kept.';

-- A member's waiting list count shows the waiting entries they have not been shown yet.

CREATE TABLE ember_schema.waiting_list_seen
(
    list_id    INTEGER NOT NULL REFERENCES ember_schema.waiting_list (id) ON DELETE CASCADE,
    member_id  INTEGER NOT NULL REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    seen_up_to INTEGER NOT NULL,
    PRIMARY KEY (list_id, member_id)
);

COMMENT ON TABLE ember_schema.waiting_list_seen IS
    'How far a member has looked at a waiting list. The sidebar counts the waiting entries the member has not been shown yet.';
COMMENT ON COLUMN ember_schema.waiting_list_seen.list_id IS 'References the waiting list.';
COMMENT ON COLUMN ember_schema.waiting_list_seen.member_id IS 'References the station member who looked at the list.';
COMMENT ON COLUMN ember_schema.waiting_list_seen.seen_up_to IS
    'The highest entry id the member was shown on the list. Entries with a higher id count as new for them. An id rather than a time, because the creation time of an entry can be set back by hand.';

-- A lending station bundles gear of one inventory into a set that partner stations borrow as one: a kind
-- in a number, or a single piece. A set is only offered whole, and sending a request turns it into the
-- lines of its parts.

CREATE TABLE ember_schema.inventory_set
(
    id           SERIAL PRIMARY KEY,
    inventory_id INTEGER     NOT NULL REFERENCES ember_schema.inventory (id) ON DELETE CASCADE,
    name         TEXT        NOT NULL CHECK (btrim(name) <> ''),
    description  TEXT        NOT NULL DEFAULT '',
    picture_key  TEXT        NULL,
    position     INTEGER     NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX inventory_set_inventory_idx ON ember_schema.inventory_set (inventory_id);

COMMENT ON TABLE ember_schema.inventory_set IS 'Gear of one inventory a lending station offers partners as one set, such as a tent with its benches and tables.';
COMMENT ON COLUMN ember_schema.inventory_set.inventory_id IS 'References the inventory whose gear the set bundles; a set never reaches into another inventory.';
COMMENT ON COLUMN ember_schema.inventory_set.name IS 'What partner stations see the set as, never blank.';
COMMENT ON COLUMN ember_schema.inventory_set.description IS 'What partner stations read about the set, in Markdown; empty when nobody wrote one.';
COMMENT ON COLUMN ember_schema.inventory_set.picture_key IS 'Storage key of the set''s own photo; null for none.';
COMMENT ON COLUMN ember_schema.inventory_set.position IS 'Sort position among the sets of its inventory.';
COMMENT ON COLUMN ember_schema.inventory_set.created_at IS 'When the set was made.';

CREATE TABLE ember_schema.inventory_set_part
(
    id       SERIAL PRIMARY KEY,
    set_id   INTEGER NOT NULL REFERENCES ember_schema.inventory_set (id) ON DELETE CASCADE,
    art_id   INTEGER NULL REFERENCES ember_schema.inventory_art (id) ON DELETE CASCADE,
    item_id  INTEGER NULL REFERENCES ember_schema.inventory_item (id) ON DELETE CASCADE,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    CONSTRAINT inventory_set_part_one_target CHECK ((art_id IS NULL) <> (item_id IS NULL)),
    CONSTRAINT inventory_set_part_piece_once CHECK (item_id IS NULL OR quantity = 1),
    CONSTRAINT inventory_set_part_unique UNIQUE NULLS NOT DISTINCT (set_id, art_id, item_id)
);

COMMENT ON TABLE ember_schema.inventory_set_part IS 'One part of a set: a kind in a number, or one single piece.';
COMMENT ON COLUMN ember_schema.inventory_set_part.set_id IS 'References the set the part belongs to.';
COMMENT ON COLUMN ember_schema.inventory_set_part.art_id IS 'References the kind the part counts, of the set''s inventory; null for a single piece.';
COMMENT ON COLUMN ember_schema.inventory_set_part.item_id IS 'References the single piece the part is, of the set''s inventory and of no kind; null for a kind.';
COMMENT ON COLUMN ember_schema.inventory_set_part.quantity IS 'How many of the kind one set holds; one for a single piece.';

-- A lending block can hold back a whole kind, a number of pieces of a product or a kind, or several chosen
-- pieces of one inventory at once. The pieces of a block move into a table of their own, and a block whose
-- last piece is deleted goes with it.

ALTER TABLE ember_schema.federation_inventory_block
    ADD COLUMN art_id   INTEGER NULL REFERENCES ember_schema.inventory_art (id) ON DELETE CASCADE,
    ADD COLUMN quantity INTEGER NULL CHECK (quantity IS NULL OR quantity > 0);

COMMENT ON COLUMN ember_schema.federation_inventory_block.inventory_id IS 'References the inventory the block covers, or holds the chosen pieces of. NULL for a block of the whole station.';
COMMENT ON COLUMN ember_schema.federation_inventory_block.art_id IS 'References the kind the block covers, of its inventory. NULL unless the block covers a kind.';
COMMENT ON COLUMN ember_schema.federation_inventory_block.quantity IS 'How many pieces of its inventory or kind the block holds back. NULL holds back all of them.';

CREATE TABLE ember_schema.federation_inventory_block_item
(
    block_id INTEGER NOT NULL REFERENCES ember_schema.federation_inventory_block (id) ON DELETE CASCADE,
    item_id  INTEGER NOT NULL REFERENCES ember_schema.inventory_item (id) ON DELETE CASCADE,
    PRIMARY KEY (block_id, item_id)
);

CREATE INDEX idx_federation_inventory_block_item_item
    ON ember_schema.federation_inventory_block_item (item_id);

COMMENT ON TABLE ember_schema.federation_inventory_block_item IS 'A piece a lending block holds back by name; a block with pieces covers exactly these.';
COMMENT ON COLUMN ember_schema.federation_inventory_block_item.block_id IS 'References the block.';
COMMENT ON COLUMN ember_schema.federation_inventory_block_item.item_id IS 'References the piece held back, of the block''s inventory.';

INSERT INTO ember_schema.federation_inventory_block_item (block_id, item_id)
SELECT id, item_id
FROM ember_schema.federation_inventory_block
WHERE item_id IS NOT NULL;

UPDATE ember_schema.federation_inventory_block b
SET inventory_id = ii.inventory_id
FROM ember_schema.inventory_item ii
WHERE b.item_id = ii.id;

ALTER TABLE ember_schema.federation_inventory_block
    DROP COLUMN item_id;

CREATE OR REPLACE FUNCTION ember_schema.federation_inventory_block_drop_emptied() RETURNS TRIGGER AS
$$
BEGIN
    DELETE
    FROM ember_schema.federation_inventory_block b
    WHERE b.id = OLD.block_id
      AND NOT EXISTS (SELECT 1 FROM ember_schema.federation_inventory_block_item bi WHERE bi.block_id = OLD.block_id);
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER federation_inventory_block_drop_emptied
    AFTER DELETE
    ON ember_schema.federation_inventory_block_item
    FOR EACH ROW
EXECUTE FUNCTION ember_schema.federation_inventory_block_drop_emptied();

-- A procurement is planned first and ordered later, and can replace a lost or damaged piece. A replaced piece
-- is written into the loss book and then deleted, so the book keeps how much a member has lost.

ALTER TABLE ember_schema.equipment_procurement
    ADD COLUMN ordered_at       TIMESTAMP NULL,
    ADD COLUMN ordered_by       INTEGER   NULL REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    ADD COLUMN replaces_item_id INTEGER   NULL REFERENCES ember_schema.inventory_item (id) ON DELETE SET NULL;

COMMENT ON COLUMN ember_schema.equipment_procurement.ordered_at IS 'When the procurement was ordered. NULL while it is only planned.';
COMMENT ON COLUMN ember_schema.equipment_procurement.ordered_by IS 'References the member who marked the procurement ordered, NULL while it is planned or once that member is gone.';
COMMENT ON COLUMN ember_schema.equipment_procurement.replaces_item_id IS 'References the lost or damaged piece the procurement replaces. NULL for a procurement of its own, and once the piece is booked as replaced.';

CREATE UNIQUE INDEX equipment_procurement_open_per_replaced_item
    ON ember_schema.equipment_procurement (replaces_item_id)
    WHERE replaces_item_id IS NOT NULL AND fulfilled_at IS NULL;

CREATE TABLE ember_schema.inventory_item_loss
(
    id             SERIAL PRIMARY KEY,
    station_id     INTEGER   NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    inventory_id   INTEGER   NULL REFERENCES ember_schema.inventory (id) ON DELETE SET NULL,
    inventory_name TEXT      NOT NULL,
    member_id      INTEGER   NULL REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    member_name    TEXT      NULL,
    item_name      TEXT      NOT NULL,
    internal_id    TEXT      NULL,
    size_label     TEXT      NULL,
    lost_at        TIMESTAMP NULL,
    damaged_at     TIMESTAMP NULL,
    note           TEXT      NULL,
    replaced_at    TIMESTAMP NOT NULL DEFAULT now(),
    replaced_by    INTEGER   NULL REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    procurement_id INTEGER   NULL REFERENCES ember_schema.equipment_procurement (id) ON DELETE SET NULL
);

CREATE INDEX idx_inventory_item_loss_station ON ember_schema.inventory_item_loss (station_id);
CREATE INDEX idx_inventory_item_loss_member ON ember_schema.inventory_item_loss (member_id);

COMMENT ON TABLE ember_schema.inventory_item_loss IS 'A lost or damaged piece that was replaced and deleted, kept so the station can see how much each member has lost.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.id IS 'Primary key.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.station_id IS 'References the station the piece belonged to.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.inventory_id IS 'References the inventory the piece was in, NULL once that inventory is deleted.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.inventory_name IS 'The name of that inventory when the piece was replaced.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.member_id IS 'References the member who had the piece last, NULL when nobody had it or once the member is gone.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.member_name IS 'The name of that member when the piece was replaced.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.item_name IS 'The name of the piece.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.internal_id IS 'The number on the piece, if it had one.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.size_label IS 'The size of the piece, if its inventory has sizes.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.lost_at IS 'When the piece was reported lost, NULL for a damaged piece.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.damaged_at IS 'When the piece was marked damaged, NULL for a piece that was only lost.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.note IS 'The loss note or damage note of the piece.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.replaced_at IS 'When the piece was booked as replaced.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.replaced_by IS 'References the member who booked it, or who recorded the delivery of its replacement.';
COMMENT ON COLUMN ember_schema.inventory_item_loss.procurement_id IS 'References the procurement that brought the replacement, NULL for a replacement booked by hand.';

-- A quiz question can carry pictures besides its main one, such as one picture for each item a learner
-- matches a term to.

CREATE TABLE ember_schema.quiz_question_picture
(
    id          SERIAL PRIMARY KEY,
    question_id INTEGER   NOT NULL REFERENCES ember_schema.quiz_question (id) ON DELETE CASCADE,
    picture_key UUID      NOT NULL DEFAULT gen_random_uuid(),
    created_at  TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_quiz_question_picture_question ON ember_schema.quiz_question_picture (question_id);
CREATE INDEX idx_quiz_question_picture_key ON ember_schema.quiz_question_picture (picture_key);

COMMENT ON TABLE ember_schema.quiz_question_picture IS 'A picture of a quiz question besides its main one. The question''s config names the pictures it uses by their key, which a station transfer keeps as it is.';
COMMENT ON COLUMN ember_schema.quiz_question_picture.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.quiz_question_picture.picture_key IS 'Random key the question''s config names the picture by, and the storage key of its file. A copy of a picture into a catalog gets a new key; lookups always go through the station.';
COMMENT ON COLUMN ember_schema.quiz_question_picture.question_id IS 'The question the picture belongs to. The picture goes when the question goes.';
COMMENT ON COLUMN ember_schema.quiz_question_picture.created_at IS 'When the picture was uploaded.';

-- A quiz test can be printed as paper sheets, each with a code of its own that leads back to it, so the
-- answers written on a returned sheet can be entered and graded later.

CREATE TABLE ember_schema.quiz_paper_sheet
(
    id         SERIAL PRIMARY KEY,
    test_id    INTEGER   NOT NULL REFERENCES ember_schema.quiz_test (id) ON DELETE CASCADE,
    code       TEXT      NOT NULL UNIQUE,
    member_id  INTEGER   NULL REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    printed_by INTEGER   NULL REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    printed_at TIMESTAMP NOT NULL DEFAULT now(),
    snapshot   JSONB     NOT NULL,
    attempt_id INTEGER   NULL REFERENCES ember_schema.quiz_test_attempt (id) ON DELETE SET NULL,
    voided_at  TIMESTAMP NULL
);

CREATE INDEX idx_quiz_paper_sheet_test ON ember_schema.quiz_paper_sheet (test_id);
CREATE INDEX idx_quiz_paper_sheet_attempt ON ember_schema.quiz_paper_sheet (attempt_id) WHERE attempt_id IS NOT NULL;

COMMENT ON TABLE ember_schema.quiz_paper_sheet IS 'One printed sheet of a quiz test. Its code is printed on it as text and as a QR code, and leads to the page where its answers are entered.';
COMMENT ON COLUMN ember_schema.quiz_paper_sheet.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.quiz_paper_sheet.test_id IS 'The test the sheet was printed from. The sheet goes when the test goes.';
COMMENT ON COLUMN ember_schema.quiz_paper_sheet.code IS 'Short random code printed on the sheet, which the entry page is reached by.';
COMMENT ON COLUMN ember_schema.quiz_paper_sheet.member_id IS 'The person the sheet was printed for, whose name is on it; null for a blank sheet, whose person is chosen when its answers are entered.';
COMMENT ON COLUMN ember_schema.quiz_paper_sheet.printed_by IS 'Who printed the sheet; null once that member is gone.';
COMMENT ON COLUMN ember_schema.quiz_paper_sheet.printed_at IS 'When the sheet was printed.';
COMMENT ON COLUMN ember_schema.quiz_paper_sheet.snapshot IS 'The questions as printed: their configs, points and the seed their options were shuffled with, so entering and grading follow the sheet even after the questions change.';
COMMENT ON COLUMN ember_schema.quiz_paper_sheet.attempt_id IS 'The attempt the sheet''s answers were entered as; null until they are entered.';
COMMENT ON COLUMN ember_schema.quiz_paper_sheet.voided_at IS 'When the sheet was voided, so its code no longer leads to entering answers; null while it is valid.';

-- A quiz test can have a practical part: one protocol run whose examiners the person sees after the theory,
-- and whose points are added to the test's. The test can set a pass threshold over both together.

ALTER TABLE ember_schema.quiz_test
    ADD COLUMN run_id         INTEGER NULL REFERENCES ember_schema.test_protocol_run (id) ON DELETE SET NULL,
    ADD COLUMN pass_threshold INTEGER NULL CHECK (pass_threshold BETWEEN 0 AND 100);

ALTER TABLE ember_schema.quiz_test_attempt
    ADD COLUMN run_member_id INTEGER NULL REFERENCES ember_schema.test_protocol_run_member (id) ON DELETE SET NULL;

CREATE UNIQUE INDEX idx_quiz_test_attempt_run_member ON ember_schema.quiz_test_attempt (run_member_id)
    WHERE run_member_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.quiz_test.run_id IS 'The protocol run that is the practical part of the test; null for a test without one. Its points count into the test''s result.';
COMMENT ON COLUMN ember_schema.quiz_test.pass_threshold IS 'Percent of the theory and practical points together a person needs to pass; null when the test sets none.';
COMMENT ON COLUMN ember_schema.quiz_test_attempt.run_member_id IS 'The person''s entry in the test''s protocol run whose points count into this attempt; null until there is one. Each run entry counts for one attempt at most.';

-- An attempt shuffles the answers of its questions from a seed of its own, so the screen, the solution and
-- a printed sheet show one attempt alike.
ALTER TABLE ember_schema.quiz_test_attempt
    ADD COLUMN seed BIGINT NOT NULL DEFAULT floor(random() * 9007199254740991)::BIGINT;

COMMENT ON COLUMN ember_schema.quiz_test_attempt.seed IS 'What the options, items, steps, terms and pictures of the attempt''s questions are shuffled with; an attempt entered from a paper sheet takes the sheet''s seed, so it is shown as it was printed.';

-- A gap question writes every answer in square brackets where it belongs and carries a fixed title. In the
-- older form a run of underscores, however long, was one gap and took the answer at its position; answers
-- without a run are added to the end, a run without an answer becomes [?].
DO $$
DECLARE
    question  RECORD;
    gap_text  TEXT;
    answers   JSONB;
    pieces    TEXT[];
    written   TEXT;
    slot      INTEGER;
BEGIN
    FOR question IN
        SELECT q.id, q.title, q.config, s.locale
          FROM ember_schema.quiz_question q
          JOIN ember_schema.quiz_catalog c ON c.id = q.catalog_id
          JOIN ember_schema.station s ON s.id = c.station_id
         WHERE q.question_type = 'FILL_IN_THE_BLANK'
    LOOP
        gap_text := coalesce(question.config ->> 'text', '');
        answers := CASE WHEN jsonb_typeof(question.config -> 'answers') = 'array'
                        THEN question.config -> 'answers' ELSE '[]'::jsonb END;
        IF btrim(gap_text) = '' THEN
            gap_text := coalesce(question.title, '');
        END IF;
        IF gap_text !~ '\[[^]]*\]' THEN
            pieces := regexp_split_to_array(gap_text, '_+');
            written := pieces[1];
            FOR slot IN 2 .. coalesce(array_length(pieces, 1), 1) LOOP
                written := written || '[' || coalesce(nullif(btrim(answers ->> (slot - 2)), ''), '?') || ']'
                    || pieces[slot];
            END LOOP;
            FOR slot IN coalesce(array_length(pieces, 1), 1) - 1 .. jsonb_array_length(answers) - 1 LOOP
                written := written || ' [' || btrim(answers ->> slot) || ']';
            END LOOP;
            gap_text := btrim(written);
        END IF;
        UPDATE ember_schema.quiz_question
           SET config = jsonb_set(
                   jsonb_set(config, '{text}', to_jsonb(gap_text)),
                   '{answers}',
                   coalesce((SELECT jsonb_agg(btrim(found.parts[1]))
                               FROM regexp_matches(gap_text, '\[([^]]*)\]', 'g') AS found(parts)), '[]'::jsonb)),
               title  = CASE WHEN question.locale LIKE 'en%' THEN 'Fill in the gaps.' ELSE 'Ergänze den Lückentext.' END
         WHERE id = question.id;
    END LOOP;
END
$$;

-- Reading and editing members no longer bring member documents along. Whoever held a member permission
-- that reached them is given the document permission of their own, so nothing changes until a station
-- gives the two apart.

INSERT INTO ember_schema.station_user_type_permission (station_id, user_type, permission_id)
SELECT held.station_id, held.user_type, child.id
FROM ember_schema.station_user_type_permission held
         JOIN ember_schema.station_permission parent ON parent.id = held.permission_id
         JOIN (VALUES ('MEMBER_READ', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_NOTES', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_CHANGES', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_EXPORT', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_EDIT', 'DOCUMENT_EDIT_MEMBER'),
                      ('MEMBER_MANAGER', 'DOCUMENT_EDIT_MEMBER')) AS inclusion(parent, child)
              ON inclusion.parent = parent.name
         JOIN ember_schema.station_permission child ON child.name = inclusion.child
ON CONFLICT DO NOTHING;

INSERT INTO ember_schema.member_group_permission (group_id, permission_id)
SELECT held.group_id, child.id
FROM ember_schema.member_group_permission held
         JOIN ember_schema.station_permission parent ON parent.id = held.permission_id
         JOIN (VALUES ('MEMBER_READ', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_NOTES', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_CHANGES', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_EXPORT', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_EDIT', 'DOCUMENT_EDIT_MEMBER'),
                      ('MEMBER_MANAGER', 'DOCUMENT_EDIT_MEMBER')) AS inclusion(parent, child)
              ON inclusion.parent = parent.name
         JOIN ember_schema.station_permission child ON child.name = inclusion.child
ON CONFLICT DO NOTHING;

INSERT INTO ember_schema.station_member_permission (member_id, permission_id)
SELECT held.member_id, child.id
FROM ember_schema.station_member_permission held
         JOIN ember_schema.station_permission parent ON parent.id = held.permission_id
         JOIN (VALUES ('MEMBER_READ', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_NOTES', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_CHANGES', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_EXPORT', 'DOCUMENT_READ_MEMBER'),
                      ('MEMBER_EDIT', 'DOCUMENT_EDIT_MEMBER'),
                      ('MEMBER_MANAGER', 'DOCUMENT_EDIT_MEMBER')) AS inclusion(parent, child)
              ON inclusion.parent = parent.name
         JOIN ember_schema.station_permission child ON child.name = inclusion.child
ON CONFLICT DO NOTHING;

-- A place question can be the location the calendar shows for its appointment. Where a station kept the
-- meeting point the templates offer, that place question becomes the calendar's location, unless another
-- place of the same form already is. Only the first such question of a form is marked.

UPDATE ember_schema.event_field f
SET config = jsonb_set(COALESCE(f.config, '{}'::JSONB), '{calendarLocation}', 'true'::JSONB)
WHERE f.id IN (SELECT DISTINCT ON (m.event_id) m.id
               FROM ember_schema.event_field m
               WHERE m.field_type = 'LOCATION'
                 AND lower(trim(m.name)) IN ('treffpunkt', 'meeting point')
               ORDER BY m.event_id, m.position, m.id)
  AND NOT EXISTS (SELECT 1
                  FROM ember_schema.event_field o
                  WHERE o.event_id = f.event_id
                    AND (o.config ->> 'calendarLocation')::BOOLEAN IS TRUE);

UPDATE ember_schema.event_template_field f
SET config = jsonb_set(COALESCE(f.config, '{}'::JSONB), '{calendarLocation}', 'true'::JSONB)
WHERE f.id IN (SELECT DISTINCT ON (m.template_id) m.id
               FROM ember_schema.event_template_field m
               WHERE m.field_type = 'LOCATION'
                 AND lower(trim(m.name)) IN ('treffpunkt', 'meeting point')
               ORDER BY m.template_id, m.position, m.id)
  AND NOT EXISTS (SELECT 1
                  FROM ember_schema.event_template_field o
                  WHERE o.template_id = f.template_id
                    AND (o.config ->> 'calendarLocation')::BOOLEAN IS TRUE);

UPDATE ember_schema.event_group_field f
SET config = jsonb_set(COALESCE(f.config, '{}'::JSONB), '{calendarLocation}', 'true'::JSONB)
WHERE f.id IN (SELECT DISTINCT ON (m.event_group_id) m.id
               FROM ember_schema.event_group_field m
               WHERE m.field_type = 'LOCATION'
                 AND lower(trim(m.name)) IN ('treffpunkt', 'meeting point')
               ORDER BY m.event_group_id, m.position, m.id)
  AND NOT EXISTS (SELECT 1
                  FROM ember_schema.event_group_field o
                  WHERE o.event_group_id = f.event_group_id
                    AND (o.config ->> 'calendarLocation')::BOOLEAN IS TRUE);

-- The day it is at a station, in the station's own time zone, for the rules about lending that read today.

CREATE OR REPLACE FUNCTION ember_schema.station_day(time_zone TEXT) RETURNS DATE
    LANGUAGE plpgsql
    STABLE
AS
$$
BEGIN
    RETURN (now() AT TIME ZONE coalesce(time_zone, 'UTC'))::DATE;
EXCEPTION
    WHEN invalid_parameter_value THEN
        RETURN (now() AT TIME ZONE 'UTC')::DATE;
END;
$$;

COMMENT ON FUNCTION ember_schema.station_day(TEXT)
    IS 'The current day in a station''s time zone, UTC where the zone is missing or not known to the database. Region names (Europe/Berlin) agree with Java; offset spellings such as UTC+3 are read by the database with the sign reversed.';
