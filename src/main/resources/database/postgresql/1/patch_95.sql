-- A station keeps its money: the parties it belongs to, the accounts it sits in, and who may see and book on each account.

CREATE TABLE ember_schema.finance_holder
(
    id                    SERIAL PRIMARY KEY,
    station_id            INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    name                  TEXT        NOT NULL,
    address               TEXT        NOT NULL DEFAULT '',
    tax_number            TEXT,
    tax_office            TEXT,
    exemption_notice_date DATE,
    exempt_purposes       TEXT,
    signatory             TEXT,
    vat_note              TEXT,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_finance_holder_station ON ember_schema.finance_holder (station_id);

COMMENT ON TABLE ember_schema.finance_holder IS
    'A legal party money of a station belongs to: the station itself, its support association, its youth group or a person. Outgoing receipts and invoices are issued in its name.';
COMMENT ON COLUMN ember_schema.finance_holder.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_holder.station_id IS 'References the station that keeps the holder.';
COMMENT ON COLUMN ember_schema.finance_holder.name IS 'The holder''s legal name as it appears on receipts and invoices.';
COMMENT ON COLUMN ember_schema.finance_holder.address IS 'The holder''s postal address, several lines, empty when not entered.';
COMMENT ON COLUMN ember_schema.finance_holder.tax_number IS 'The holder''s tax number, or NULL when it has none on record.';
COMMENT ON COLUMN ember_schema.finance_holder.tax_office IS 'The tax office that issued the holder''s exemption notice, or NULL.';
COMMENT ON COLUMN ember_schema.finance_holder.exemption_notice_date IS 'The date of the holder''s latest tax exemption notice, or NULL. Donation receipts are only offered for a holder that has one.';
COMMENT ON COLUMN ember_schema.finance_holder.exempt_purposes IS 'The purposes the holder is recognised for, as printed on donation receipts, or NULL.';
COMMENT ON COLUMN ember_schema.finance_holder.signatory IS 'The person who signs the holder''s receipts and invoices, or NULL.';
COMMENT ON COLUMN ember_schema.finance_holder.vat_note IS 'The note an invoice of a holder not subject to VAT prints instead of a VAT rate, or NULL when the holder charges VAT.';
COMMENT ON COLUMN ember_schema.finance_holder.created_at IS 'When the holder was added.';

CREATE TABLE ember_schema.finance_account
(
    id                          SERIAL PRIMARY KEY,
    station_id                  INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    holder_id                   INTEGER     NOT NULL REFERENCES ember_schema.finance_holder (id) ON DELETE RESTRICT,
    name                        TEXT        NOT NULL,
    kind                        TEXT        NOT NULL CHECK (kind IN ('BANK', 'CASH', 'CLEARING')),
    iban                        TEXT,
    bic                         TEXT,
    bank_name                   TEXT,
    archived                    BOOLEAN     NOT NULL DEFAULT FALSE,
    bookkeeper_restriction_mode TEXT        NOT NULL DEFAULT 'AND' CHECK (bookkeeper_restriction_mode IN ('AND', 'OR')),
    viewer_restriction_mode     TEXT        NOT NULL DEFAULT 'AND' CHECK (viewer_restriction_mode IN ('AND', 'OR')),
    created_at                  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_finance_account_station ON ember_schema.finance_account (station_id);
CREATE INDEX idx_finance_account_holder ON ember_schema.finance_account (holder_id);

COMMENT ON TABLE ember_schema.finance_account IS
    'Where money of a station sits: a bank account, a cash box or a clearing account. It belongs to one holder. Who may book on it and who may read it is held in the two restriction tables beside it; an account naming nobody is open to nobody.';
COMMENT ON COLUMN ember_schema.finance_account.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_account.station_id IS 'References the station that keeps the account.';
COMMENT ON COLUMN ember_schema.finance_account.holder_id IS 'References the holder the money belongs to. A holder with accounts cannot be removed.';
COMMENT ON COLUMN ember_schema.finance_account.name IS 'The account''s name as the station calls it.';
COMMENT ON COLUMN ember_schema.finance_account.kind IS 'BANK for a bank account, CASH for a cash box, CLEARING for an account that only passes money through.';
COMMENT ON COLUMN ember_schema.finance_account.iban IS 'The IBAN of a bank account, without spaces, or NULL.';
COMMENT ON COLUMN ember_schema.finance_account.bic IS 'The BIC of a bank account, or NULL.';
COMMENT ON COLUMN ember_schema.finance_account.bank_name IS 'The name of the bank, or NULL.';
COMMENT ON COLUMN ember_schema.finance_account.archived IS 'Whether the account is no longer in use. An archived account keeps its history and takes no new bookings.';
COMMENT ON COLUMN ember_schema.finance_account.bookkeeper_restriction_mode IS 'How the bookkeeper restrictions combine: AND or OR.';
COMMENT ON COLUMN ember_schema.finance_account.viewer_restriction_mode IS 'How the viewer restrictions combine: AND or OR.';
COMMENT ON COLUMN ember_schema.finance_account.created_at IS 'When the account was added.';

CREATE TABLE ember_schema.finance_account_bookkeeper_restriction
(
    id         SERIAL PRIMARY KEY,
    account_id INT NOT NULL REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    user_type  TEXT,
    group_id   INT REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id     INT REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    member_id  INT REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    CHECK (num_nonnulls(user_type, group_id, tag_id, member_id) = 1)
);

CREATE INDEX idx_finance_account_bookkeeper_restriction_account
    ON ember_schema.finance_account_bookkeeper_restriction (account_id);

COMMENT ON TABLE ember_schema.finance_account_bookkeeper_restriction IS
    'Who keeps the books of a finance account: books on it, pays its invoices, imports its statements. Empty means nobody.';
COMMENT ON COLUMN ember_schema.finance_account_bookkeeper_restriction.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_account_bookkeeper_restriction.account_id IS 'The account the bookkeepers book on.';
COMMENT ON COLUMN ember_schema.finance_account_bookkeeper_restriction.user_type IS
    'Required user type. Exactly one of user_type/group_id/tag_id/member_id must be set.';
COMMENT ON COLUMN ember_schema.finance_account_bookkeeper_restriction.group_id IS 'Required group membership.';
COMMENT ON COLUMN ember_schema.finance_account_bookkeeper_restriction.tag_id IS 'Required tag.';
COMMENT ON COLUMN ember_schema.finance_account_bookkeeper_restriction.member_id IS
    'Specific member (always OR-connected, bypasses AND/OR mode).';

CREATE TABLE ember_schema.finance_account_viewer_restriction
(
    id         SERIAL PRIMARY KEY,
    account_id INT NOT NULL REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    user_type  TEXT,
    group_id   INT REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id     INT REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    member_id  INT REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    CHECK (num_nonnulls(user_type, group_id, tag_id, member_id) = 1)
);

CREATE INDEX idx_finance_account_viewer_restriction_account
    ON ember_schema.finance_account_viewer_restriction (account_id);

COMMENT ON TABLE ember_schema.finance_account_viewer_restriction IS
    'Who reads a finance account without booking on it, such as the board or the cash auditors. Empty means nobody beyond its bookkeepers.';
COMMENT ON COLUMN ember_schema.finance_account_viewer_restriction.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_account_viewer_restriction.account_id IS 'The account the viewers read.';
COMMENT ON COLUMN ember_schema.finance_account_viewer_restriction.user_type IS
    'Required user type. Exactly one of user_type/group_id/tag_id/member_id must be set.';
COMMENT ON COLUMN ember_schema.finance_account_viewer_restriction.group_id IS 'Required group membership.';
COMMENT ON COLUMN ember_schema.finance_account_viewer_restriction.tag_id IS 'Required tag.';
COMMENT ON COLUMN ember_schema.finance_account_viewer_restriction.member_id IS
    'Specific member (always OR-connected, bypasses AND/OR mode).';

INSERT INTO ember_schema.station_permission (name)
VALUES ('FINANCE_MANAGER')
ON CONFLICT (name) DO NOTHING;
