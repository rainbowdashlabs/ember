-- A station keeps its money: the parties it belongs to, the accounts it sits in, and who may see and book on each account.

CREATE TABLE ember_schema.finance_holder
(
    id                    SERIAL PRIMARY KEY,
    station_id            INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    name                  TEXT        NOT NULL,
    address               TEXT        NOT NULL DEFAULT '',
    tax_number            TEXT,
    tax_office            TEXT,
    exemption_kind        TEXT CHECK (exemption_kind IN ('EXEMPTION_NOTICE', 'TAX_ASSESSMENT_ANNEX', 'SEPARATE_FINDING_60A')),
    exemption_notice_date DATE,
    exemption_period_from INTEGER,
    exemption_period_to   INTEGER,
    exempt_purposes       TEXT,
    signatory             TEXT,
    vat_note              TEXT,
    vat_liable            BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT finance_holder_exemption_period CHECK (
        (exemption_period_from IS NULL) = (exemption_period_to IS NULL)
            AND exemption_period_from BETWEEN 1900 AND 2999
            AND exemption_period_to BETWEEN 1900 AND 2999
            AND exemption_period_from <= exemption_period_to),
    CONSTRAINT finance_holder_exemption_kind CHECK (exemption_notice_date IS NULL OR exemption_kind IS NOT NULL),
    CONSTRAINT finance_holder_exemption_finding_period CHECK (
        exemption_kind IS DISTINCT FROM 'SEPARATE_FINDING_60A' OR exemption_period_from IS NULL)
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
COMMENT ON COLUMN ember_schema.finance_holder.exemption_kind IS 'What the holder''s notice is: EXEMPTION_NOTICE (Freistellungsbescheid), TAX_ASSESSMENT_ANNEX (Anlage zum Körperschaftsteuerbescheid) or SEPARATE_FINDING_60A (Feststellungsbescheid nach § 60a AO for a newly founded body); set whenever a notice date is. Donation receipts print the sentence of the official form for the kind.';
COMMENT ON COLUMN ember_schema.finance_holder.exemption_notice_date IS 'The date of the holder''s latest tax exemption notice, or NULL. Donation receipts are only issued for a holder that has one, and only while it is at most five years old on the day of issue, three years for a finding under § 60a AO.';
COMMENT ON COLUMN ember_schema.finance_holder.exemption_period_from IS 'The first year of the assessment period the exemption notice covers, or NULL with the last year and always for a finding under § 60a AO, which covers none. Donation receipts print the period.';
COMMENT ON COLUMN ember_schema.finance_holder.exemption_period_to IS 'The last year of the assessment period the exemption notice covers, not before the first, or NULL with the first year.';
COMMENT ON COLUMN ember_schema.finance_holder.exempt_purposes IS 'The purposes the holder is recognised for, as printed on donation receipts, or NULL.';
COMMENT ON COLUMN ember_schema.finance_holder.signatory IS 'The person who signs the holder''s receipts and invoices, or NULL.';
COMMENT ON COLUMN ember_schema.finance_holder.vat_note IS 'The note an invoice of a holder not subject to VAT prints instead of a VAT rate, or NULL when the holder charges VAT.';
COMMENT ON COLUMN ember_schema.finance_holder.vat_liable IS 'Whether the holder is liable to VAT. A holder not liable, a small business under § 19 UStG or one exempt, charges every invoice position at 0 % and prints its VAT note instead; one that is liable charges 0, 7 or 19 % per position.';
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
    open_to_members             BOOLEAN     NOT NULL DEFAULT FALSE,
    bookkeeper_restriction_mode TEXT        NOT NULL DEFAULT 'AND' CHECK (bookkeeper_restriction_mode IN ('AND', 'OR')),
    viewer_restriction_mode     TEXT        NOT NULL DEFAULT 'AND' CHECK (viewer_restriction_mode IN ('AND', 'OR')),
    created_at                  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_finance_account_station ON ember_schema.finance_account (station_id);
CREATE INDEX idx_finance_account_holder ON ember_schema.finance_account (holder_id);

COMMENT ON TABLE ember_schema.finance_account IS
    'Where money of a station sits: a bank account, a cash box or a clearing account. It belongs to one holder. Who may book on it and who may read it is held in the two restriction tables beside it; an account naming nobody and not open to every member is open to nobody.';
COMMENT ON COLUMN ember_schema.finance_account.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_account.station_id IS 'References the station that keeps the account.';
COMMENT ON COLUMN ember_schema.finance_account.holder_id IS 'References the holder the money belongs to. A holder with accounts cannot be removed.';
COMMENT ON COLUMN ember_schema.finance_account.name IS 'The account''s name as the station calls it.';
COMMENT ON COLUMN ember_schema.finance_account.kind IS 'BANK for a bank account, CASH for a cash box, CLEARING for an account that only passes money through.';
COMMENT ON COLUMN ember_schema.finance_account.iban IS 'The IBAN of a bank account, without spaces, or NULL.';
COMMENT ON COLUMN ember_schema.finance_account.bic IS 'The BIC of a bank account, or NULL.';
COMMENT ON COLUMN ember_schema.finance_account.bank_name IS 'The name of the bank, or NULL.';
COMMENT ON COLUMN ember_schema.finance_account.archived IS 'Whether the account is no longer in use. An archived account keeps its history and takes no new bookings.';
COMMENT ON COLUMN ember_schema.finance_account.open_to_members IS 'Whether every member of the station reads the account as a viewer. It is never shown outside the station.';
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

-- A station sets when its financial year starts and who sees its budgets, sorts its money into categories and sets budgets aside, split into parts and looked after by their owners.

CREATE TABLE ember_schema.finance_settings
(
    station_id        INTEGER  PRIMARY KEY REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    year_start_month  SMALLINT NOT NULL DEFAULT 1 CHECK (year_start_month BETWEEN 1 AND 12),
    budget_visibility TEXT     NOT NULL DEFAULT 'ACCOUNT_READERS' CHECK (budget_visibility IN ('ACCOUNT_READERS', 'MEMBERS', 'PUBLIC')),
    reimburse_granted_at TIMESTAMPTZ
);

COMMENT ON TABLE ember_schema.finance_settings IS
    'How a station keeps its finances. A station without a row keeps the defaults: a financial year that is the calendar year.';
COMMENT ON COLUMN ember_schema.finance_settings.station_id IS 'References the station the settings belong to.';
COMMENT ON COLUMN ember_schema.finance_settings.year_start_month IS
    'The month the financial year starts in, 1 for January. A financial year is named after the calendar year it starts in.';
COMMENT ON COLUMN ember_schema.finance_settings.budget_visibility IS
    'Who sees the station''s budgets: ACCOUNT_READERS for the people who read an account (each account''s budgets to its readers), MEMBERS for every member holding FINANCE_BUDGET_READ, PUBLIC also for anybody on the station''s public pages. Open budgets show amounts and use, never bookings or names.';
COMMENT ON COLUMN ember_schema.finance_settings.reimburse_granted_at IS
    'When the station first switched finance on and its Team type was granted to request reimbursements; NULL while that never happened. Switching finance off and on again grants nothing a second time.';

CREATE TABLE ember_schema.finance_address_field
(
    station_id INTEGER NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    field_id   INTEGER NOT NULL REFERENCES ember_schema.profile_field (id) ON DELETE CASCADE,
    position   INTEGER NOT NULL,
    PRIMARY KEY (station_id, field_id)
);

COMMENT ON TABLE ember_schema.finance_address_field IS
    'The profile fields a member''s postal address is read from for the donation receipts members draw themselves, in the order they are printed, one line each.';
COMMENT ON COLUMN ember_schema.finance_address_field.station_id IS 'References the station whose setting it is.';
COMMENT ON COLUMN ember_schema.finance_address_field.field_id IS 'References the profile field read for one line of the address.';
COMMENT ON COLUMN ember_schema.finance_address_field.position IS 'Where the line stands in the address, the smallest first.';

CREATE TABLE ember_schema.finance_category
(
    id           SERIAL PRIMARY KEY,
    station_id   INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    parent_id    INTEGER REFERENCES ember_schema.finance_category (id) ON DELETE RESTRICT,
    name         TEXT        NOT NULL,
    direction    TEXT        NOT NULL CHECK (direction IN ('INCOME', 'EXPENSE', 'BOTH')),
    archived     BOOLEAN     NOT NULL DEFAULT FALSE,
    donation     BOOLEAN     NOT NULL DEFAULT FALSE,
    receipt_kind TEXT        NOT NULL DEFAULT 'DONATION' CHECK (receipt_kind IN ('DONATION', 'MEMBERSHIP_FEE')),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (NOT donation OR direction <> 'EXPENSE')
);

CREATE INDEX idx_finance_category_station ON ember_schema.finance_category (station_id);
CREATE UNIQUE INDEX idx_finance_category_name
    ON ember_schema.finance_category (station_id, parent_id, lower(name)) NULLS NOT DISTINCT;

COMMENT ON TABLE ember_schema.finance_category IS
    'What money of a station is for, such as protective gear or membership dues. Categories are flat with one optional level below a parent.';
COMMENT ON COLUMN ember_schema.finance_category.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_category.station_id IS 'References the station that keeps the category.';
COMMENT ON COLUMN ember_schema.finance_category.parent_id IS 'References the category this one sits below, or NULL for a top-level category. A parent has no parent of its own.';
COMMENT ON COLUMN ember_schema.finance_category.name IS 'The category''s name, unique below its parent ignoring case.';
COMMENT ON COLUMN ember_schema.finance_category.direction IS 'Which money the category takes: INCOME, EXPENSE or BOTH.';
COMMENT ON COLUMN ember_schema.finance_category.archived IS 'Whether the category is no longer offered for new bookings. It keeps its history.';
COMMENT ON COLUMN ember_schema.finance_category.donation IS 'Whether income in the category is donations, for which a donation receipt is offered. Never set on a category of spending.';
COMMENT ON COLUMN ember_schema.finance_category.receipt_kind IS 'What a donation receipt confirms for income in the category: DONATION for a gift of money or MEMBERSHIP_FEE for dues to a charitable association. Read only where donation is set.';
COMMENT ON COLUMN ember_schema.finance_category.created_at IS 'When the category was added.';

CREATE TABLE ember_schema.finance_budget
(
    id                     SERIAL PRIMARY KEY,
    station_id             INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    category_id            INTEGER     NOT NULL REFERENCES ember_schema.finance_category (id) ON DELETE CASCADE,
    account_id             INTEGER REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    parent_id              INTEGER REFERENCES ember_schema.finance_budget (id) ON DELETE CASCADE,
    name                   TEXT        NOT NULL DEFAULT '',
    year                   INTEGER     NOT NULL,
    spending_cents         BIGINT      NOT NULL DEFAULT 0 CHECK (spending_cents >= 0),
    income_cents           BIGINT      NOT NULL DEFAULT 0 CHECK (income_cents >= 0),
    owner_restriction_mode TEXT NOT NULL DEFAULT 'AND' CHECK (owner_restriction_mode IN ('AND', 'OR')),
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (spending_cents > 0 OR income_cents > 0)
);

CREATE INDEX idx_finance_budget_station ON ember_schema.finance_budget (station_id, year);
CREATE INDEX idx_finance_budget_parent ON ember_schema.finance_budget (parent_id) WHERE parent_id IS NOT NULL;

COMMENT ON TABLE ember_schema.finance_budget IS
    'What a station plans for a category in one financial year, for the whole station or one account: the money it means to spend and the income it expects, such as the participants'' contributions covering part of a camp. A budget with a parent is a part of it, in the same year: its spending is set aside from the parent''s spending and its income from the parent''s income.';
COMMENT ON COLUMN ember_schema.finance_budget.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_budget.station_id IS 'References the station that sets the budget aside.';
COMMENT ON COLUMN ember_schema.finance_budget.category_id IS 'References the category the money is for. A part takes its parent''s category or one of its children.';
COMMENT ON COLUMN ember_schema.finance_budget.account_id IS 'References the account the budget is for, or NULL for the whole station. A part of a budget with an account takes the same account.';
COMMENT ON COLUMN ember_schema.finance_budget.parent_id IS 'References the budget this one is a part of, or NULL for a budget of its own. Removing a budget removes its parts.';
COMMENT ON COLUMN ember_schema.finance_budget.name IS 'What the budget is for beyond its category, such as a grant, empty when nothing is added.';
COMMENT ON COLUMN ember_schema.finance_budget.year IS 'The financial year the budget is for, named after the calendar year it starts in; which days it covers follows the station''s financial year start. A part has its parent''s year.';
COMMENT ON COLUMN ember_schema.finance_budget.spending_cents IS 'The money planned to go out, in euro cents, never negative; zero where the budget plans income only. Only a category taking money out, or both ways, plans spending.';
COMMENT ON COLUMN ember_schema.finance_budget.income_cents IS 'The income expected, in euro cents, never negative; zero where the budget plans spending only. Only a category taking money in, or both ways, expects income. With spending as well, the difference is what the station carries itself.';
COMMENT ON COLUMN ember_schema.finance_budget.owner_restriction_mode IS 'How the owner restrictions combine: AND or OR.';
COMMENT ON COLUMN ember_schema.finance_budget.created_at IS 'When the budget was set aside.';

CREATE TABLE ember_schema.finance_budget_owner_restriction
(
    id        SERIAL PRIMARY KEY,
    budget_id INT NOT NULL REFERENCES ember_schema.finance_budget (id) ON DELETE CASCADE,
    user_type TEXT,
    group_id  INT REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id    INT REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    member_id INT REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    CHECK (num_nonnulls(user_type, group_id, tag_id, member_id) = 1)
);

CREATE INDEX idx_finance_budget_owner_restriction_budget
    ON ember_schema.finance_budget_owner_restriction (budget_id);

COMMENT ON TABLE ember_schema.finance_budget_owner_restriction IS
    'Who owns a budget: they always see it and everything below it, and split it into parts, shift money between the parts and remove them, without changing the budget itself or going beyond its amount. Empty means nobody.';
COMMENT ON COLUMN ember_schema.finance_budget_owner_restriction.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_budget_owner_restriction.budget_id IS 'The budget the owners look after.';
COMMENT ON COLUMN ember_schema.finance_budget_owner_restriction.user_type IS
    'Required user type. Exactly one of user_type/group_id/tag_id/member_id must be set.';
COMMENT ON COLUMN ember_schema.finance_budget_owner_restriction.group_id IS 'Required group membership.';
COMMENT ON COLUMN ember_schema.finance_budget_owner_restriction.tag_id IS 'Required tag.';
COMMENT ON COLUMN ember_schema.finance_budget_owner_restriction.member_id IS
    'Specific member (always OR-connected, bypasses AND/OR mode).';

-- A station keeps an address book of the people and companies money goes to or comes from, and members give the bank account money paid to them goes to.

CREATE TABLE ember_schema.finance_counterparty
(
    id         SERIAL PRIMARY KEY,
    station_id INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    name       TEXT        NOT NULL,
    iban       TEXT,
    bic        TEXT,
    address    TEXT        NOT NULL DEFAULT '',
    email      TEXT,
    note       TEXT        NOT NULL DEFAULT '',
    archived   BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_finance_counterparty_station ON ember_schema.finance_counterparty (station_id);

COMMENT ON TABLE ember_schema.finance_counterparty IS
    'Somebody outside the station money goes to or comes from: a supplier, a donor, an office. Members are not kept here.';
COMMENT ON COLUMN ember_schema.finance_counterparty.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_counterparty.station_id IS 'References the station whose address book holds the entry.';
COMMENT ON COLUMN ember_schema.finance_counterparty.name IS 'The name money is paid to or comes from.';
COMMENT ON COLUMN ember_schema.finance_counterparty.iban IS 'The IBAN without spaces, checked by its check digits, or NULL when none is known.';
COMMENT ON COLUMN ember_schema.finance_counterparty.bic IS 'The BIC, or NULL.';
COMMENT ON COLUMN ember_schema.finance_counterparty.address IS 'The postal address, several lines, empty when not entered.';
COMMENT ON COLUMN ember_schema.finance_counterparty.email IS 'The address invoices and receipts are sent to, or NULL.';
COMMENT ON COLUMN ember_schema.finance_counterparty.note IS 'Free text for the bookkeepers, empty when none.';
COMMENT ON COLUMN ember_schema.finance_counterparty.archived IS 'Whether the entry is no longer offered for new bookings. It keeps its history.';
COMMENT ON COLUMN ember_schema.finance_counterparty.created_at IS 'When the entry was added.';

CREATE TABLE ember_schema.finance_member_bank
(
    member_id      INTEGER     PRIMARY KEY REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    account_holder TEXT        NOT NULL,
    iban           TEXT        NOT NULL,
    bic            TEXT,
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

COMMENT ON TABLE ember_schema.finance_member_bank IS
    'The bank account money paid to a member goes to, such as a reimbursement. Entered and removed by the member; read by the people who keep the books of an account at the member''s station.';
COMMENT ON COLUMN ember_schema.finance_member_bank.member_id IS 'References the member the bank details belong to.';
COMMENT ON COLUMN ember_schema.finance_member_bank.account_holder IS 'The name the bank account is held in, which need not be the member''s.';
COMMENT ON COLUMN ember_schema.finance_member_bank.iban IS 'The IBAN without spaces, checked by its check digits.';
COMMENT ON COLUMN ember_schema.finance_member_bank.bic IS 'The BIC, or NULL.';
COMMENT ON COLUMN ember_schema.finance_member_bank.updated_at IS 'When the member last changed the details.';

-- Money is booked on accounts: income and spending with a category and who it went to or came from, and transfers between two accounts. An account's books start on a day with an opening balance, and a closed financial year takes no more bookings.

ALTER TABLE ember_schema.finance_account
    ADD COLUMN opening_balance_cents BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN opening_on            DATE;

COMMENT ON COLUMN ember_schema.finance_account.opening_balance_cents IS
    'What the account held in euro cents on the day its books start; the balance of any later day is this plus the bookings up to it.';
COMMENT ON COLUMN ember_schema.finance_account.opening_on IS
    'The day the account''s books start, or NULL when no day was set; no booking lies before it.';

CREATE TABLE ember_schema.finance_booking
(
    id                SERIAL PRIMARY KEY,
    station_id        INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    account_id        INTEGER     NOT NULL REFERENCES ember_schema.finance_account (id),
    year              INTEGER     NOT NULL,
    number            INTEGER     NOT NULL,
    booked_on         DATE        NOT NULL,
    amount_cents      BIGINT      NOT NULL CHECK (amount_cents <> 0 AND abs(amount_cents) <= 99999999999),
    category_id       INTEGER REFERENCES ember_schema.finance_category (id) ON DELETE RESTRICT,
    counterparty_id   INTEGER REFERENCES ember_schema.finance_counterparty (id) ON DELETE SET NULL,
    member_id         INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    counterparty_name TEXT        NOT NULL DEFAULT '',
    purpose           TEXT        NOT NULL DEFAULT '',
    transfer_id       UUID,
    created_by        INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (account_id, year, number),
    CHECK (transfer_id IS NOT NULL OR category_id IS NOT NULL),
    CHECK (counterparty_id IS NULL OR member_id IS NULL)
);

CREATE INDEX idx_finance_booking_account_day ON ember_schema.finance_booking (account_id, booked_on);
CREATE INDEX idx_finance_booking_category ON ember_schema.finance_booking (category_id) WHERE category_id IS NOT NULL;
CREATE INDEX idx_finance_booking_transfer ON ember_schema.finance_booking (transfer_id) WHERE transfer_id IS NOT NULL;
CREATE INDEX idx_finance_booking_member ON ember_schema.finance_booking (member_id) WHERE member_id IS NOT NULL;
CREATE INDEX idx_finance_booking_counterparty ON ember_schema.finance_booking (counterparty_id) WHERE counterparty_id IS NOT NULL;

COMMENT ON TABLE ember_schema.finance_booking IS
    'One movement of money on one account: income when the amount is above zero, spending when below. A transfer between two accounts is a pair of bookings sharing a transfer id, so it counts as neither income nor spending. Bookings are kept as the station''s records and outlive the members and address book entries they name.';
COMMENT ON COLUMN ember_schema.finance_booking.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_booking.station_id IS 'References the station whose account the booking is on.';
COMMENT ON COLUMN ember_schema.finance_booking.account_id IS 'References the account the money moved on. An account with bookings is archived rather than removed; the key is checked at the end of the statement, so a station leaving takes its bookings and accounts together.';
COMMENT ON COLUMN ember_schema.finance_booking.year IS 'The financial year the booking falls in, named after the calendar year it starts in.';
COMMENT ON COLUMN ember_schema.finance_booking.number IS 'The running number of the booking within its account and financial year, handed out by finance_booking_counter and never reused.';
COMMENT ON COLUMN ember_schema.finance_booking.booked_on IS 'The day the money moved.';
COMMENT ON COLUMN ember_schema.finance_booking.amount_cents IS 'The amount in euro cents: above zero for money coming in, below zero for money going out, never more than a transfer carries.';
COMMENT ON COLUMN ember_schema.finance_booking.category_id IS 'References what the money was for, NULL only for a transfer between accounts. A category with bookings cannot be removed.';
COMMENT ON COLUMN ember_schema.finance_booking.counterparty_id IS 'References the address book entry the money went to or came from, or NULL.';
COMMENT ON COLUMN ember_schema.finance_booking.member_id IS 'References the member the money went to or came from, or NULL.';
COMMENT ON COLUMN ember_schema.finance_booking.counterparty_name IS 'The name of whoever the money went to or came from as it was when booked, so the record stays readable when the entry or the member is gone; empty when nobody was named.';
COMMENT ON COLUMN ember_schema.finance_booking.purpose IS 'What the money was for, as it reads on the statement; empty when nothing was entered.';
COMMENT ON COLUMN ember_schema.finance_booking.transfer_id IS 'The id the two bookings of a transfer between two accounts of one station share, NULL for a booking of its own. A station that moves keeps its ids, so the same id may name a transfer of another station on this instance; only the station keeps them apart.';
COMMENT ON COLUMN ember_schema.finance_booking.created_by IS 'References the member who booked it, NULL when unknown.';
COMMENT ON COLUMN ember_schema.finance_booking.created_at IS 'When the booking was entered.';
COMMENT ON COLUMN ember_schema.finance_booking.updated_at IS 'When the booking was last changed.';

CREATE TABLE ember_schema.finance_booking_counter
(
    account_id  INTEGER NOT NULL REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    year        INTEGER NOT NULL,
    last_number INTEGER NOT NULL,
    PRIMARY KEY (account_id, year)
);

COMMENT ON TABLE ember_schema.finance_booking_counter IS
    'The last booking number handed out per account and financial year, so a number stays used when its booking is removed or moved.';
COMMENT ON COLUMN ember_schema.finance_booking_counter.account_id IS 'References the account the numbers belong to.';
COMMENT ON COLUMN ember_schema.finance_booking_counter.year IS 'The financial year the numbers belong to.';
COMMENT ON COLUMN ember_schema.finance_booking_counter.last_number IS 'The highest number handed out so far.';

CREATE TABLE ember_schema.finance_closed_year
(
    account_id INTEGER     NOT NULL REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    year       INTEGER     NOT NULL,
    closed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    closed_by  INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    PRIMARY KEY (account_id, year)
);

COMMENT ON TABLE ember_schema.finance_closed_year IS
    'A financial year of an account that is closed: its bookings are locked, and mistakes found later are corrected with a booking in an open year.';
COMMENT ON COLUMN ember_schema.finance_closed_year.account_id IS 'References the account whose year is closed.';
COMMENT ON COLUMN ember_schema.finance_closed_year.year IS 'The financial year, named after the calendar year it starts in.';
COMMENT ON COLUMN ember_schema.finance_closed_year.closed_at IS 'When the year was closed.';
COMMENT ON COLUMN ember_schema.finance_closed_year.closed_by IS 'References the member who closed it, NULL when unknown.';

-- Every account is split into funds, at least one, each belonging to one holder, so two holders sharing one bank account keep their money apart. Every booking belongs to one fund, and each fund has its own people.
CREATE TABLE ember_schema.finance_fund
(
    id                          SERIAL PRIMARY KEY,
    account_id                  INTEGER     NOT NULL REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    holder_id                   INTEGER     NOT NULL REFERENCES ember_schema.finance_holder (id) ON DELETE CASCADE,
    name                        TEXT        NOT NULL,
    opening_balance_cents       BIGINT      NOT NULL DEFAULT 0,
    archived                    BOOLEAN     NOT NULL DEFAULT FALSE,
    bookkeeper_restriction_mode TEXT        NOT NULL DEFAULT 'AND' CHECK (bookkeeper_restriction_mode IN ('AND', 'OR')),
    viewer_restriction_mode     TEXT        NOT NULL DEFAULT 'AND' CHECK (viewer_restriction_mode IN ('AND', 'OR')),
    created_at                  TIMESTAMPTZ NOT NULL DEFAULT now(),
    uid                         UUID        NOT NULL DEFAULT gen_random_uuid(),
    UNIQUE (account_id, name),
    UNIQUE (account_id, uid)
);

CREATE INDEX idx_finance_fund_holder ON ember_schema.finance_fund (holder_id);

COMMENT ON TABLE ember_schema.finance_fund IS
    'A part of an account''s money that belongs to one holder, such as the share of a youth fire brigade on the giro account of its support association. Every account has at least one fund, the first named after the account and held by its holder; each of its bookings belongs to one fund, and its balance is the sum of theirs. Whoever reads or keeps the books of the whole account does so for every fund; the two restriction tables beside it name people who read or book this fund only.';
COMMENT ON COLUMN ember_schema.finance_fund.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_fund.account_id IS 'References the account the fund is part of.';
COMMENT ON COLUMN ember_schema.finance_fund.holder_id IS 'References the holder the money of the fund belongs to. Removing a holder that funds belong to is refused before it reaches the database; removing the station removes both.';
COMMENT ON COLUMN ember_schema.finance_fund.name IS 'The fund''s name, unique within its account.';
COMMENT ON COLUMN ember_schema.finance_fund.opening_balance_cents IS 'The fund''s share of the account''s opening balance, in euro cents. The account''s opening balance is the sum over its funds.';
COMMENT ON COLUMN ember_schema.finance_fund.archived IS 'Whether the fund is no longer in use. An archived fund keeps its bookings and takes no new ones.';
COMMENT ON COLUMN ember_schema.finance_fund.bookkeeper_restriction_mode IS 'AND/OR mode for the fund''s bookkeeper restrictions.';
COMMENT ON COLUMN ember_schema.finance_fund.viewer_restriction_mode IS 'AND/OR mode for the fund''s viewer restrictions.';
COMMENT ON COLUMN ember_schema.finance_fund.created_at IS 'When the fund was set up.';
COMMENT ON COLUMN ember_schema.finance_fund.uid IS 'The public identity of the fund, by which a partner station it is shared with names it.';

CREATE TABLE ember_schema.finance_fund_bookkeeper_restriction
(
    id        SERIAL PRIMARY KEY,
    fund_id   INT NOT NULL REFERENCES ember_schema.finance_fund (id) ON DELETE CASCADE,
    user_type TEXT,
    group_id  INT REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id    INT REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    member_id INT REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    CHECK (num_nonnulls(user_type, group_id, tag_id, member_id) = 1)
);

CREATE INDEX idx_finance_fund_bookkeeper_restriction_fund ON ember_schema.finance_fund_bookkeeper_restriction (fund_id);

COMMENT ON TABLE ember_schema.finance_fund_bookkeeper_restriction IS
    'Who keeps the books of one fund: books on it and reads its bookings, without seeing the rest of the account. Empty means nobody beyond the people of the whole account.';
COMMENT ON COLUMN ember_schema.finance_fund_bookkeeper_restriction.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_fund_bookkeeper_restriction.fund_id IS 'References the fund.';
COMMENT ON COLUMN ember_schema.finance_fund_bookkeeper_restriction.user_type IS
    'Required user type. Exactly one of user_type/group_id/tag_id/member_id must be set.';
COMMENT ON COLUMN ember_schema.finance_fund_bookkeeper_restriction.group_id IS 'Required group membership.';
COMMENT ON COLUMN ember_schema.finance_fund_bookkeeper_restriction.tag_id IS 'Required tag.';
COMMENT ON COLUMN ember_schema.finance_fund_bookkeeper_restriction.member_id IS
    'Specific member (always OR-connected, bypasses AND/OR mode).';

CREATE TABLE ember_schema.finance_fund_viewer_restriction
(
    id        SERIAL PRIMARY KEY,
    fund_id   INT NOT NULL REFERENCES ember_schema.finance_fund (id) ON DELETE CASCADE,
    user_type TEXT,
    group_id  INT REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id    INT REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    member_id INT REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    CHECK (num_nonnulls(user_type, group_id, tag_id, member_id) = 1)
);

CREATE INDEX idx_finance_fund_viewer_restriction_fund ON ember_schema.finance_fund_viewer_restriction (fund_id);

COMMENT ON TABLE ember_schema.finance_fund_viewer_restriction IS
    'Who reads one fund: its balance and bookings, without seeing the rest of the account. Empty means nobody beyond the people of the whole account.';
COMMENT ON COLUMN ember_schema.finance_fund_viewer_restriction.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_fund_viewer_restriction.fund_id IS 'References the fund.';
COMMENT ON COLUMN ember_schema.finance_fund_viewer_restriction.user_type IS
    'Required user type. Exactly one of user_type/group_id/tag_id/member_id must be set.';
COMMENT ON COLUMN ember_schema.finance_fund_viewer_restriction.group_id IS 'Required group membership.';
COMMENT ON COLUMN ember_schema.finance_fund_viewer_restriction.tag_id IS 'Required tag.';
COMMENT ON COLUMN ember_schema.finance_fund_viewer_restriction.member_id IS
    'Specific member (always OR-connected, bypasses AND/OR mode).';

ALTER TABLE ember_schema.finance_booking
    ADD COLUMN fund_id INTEGER NOT NULL REFERENCES ember_schema.finance_fund (id) ON DELETE RESTRICT;

CREATE INDEX idx_finance_booking_fund ON ember_schema.finance_booking (fund_id);

COMMENT ON COLUMN ember_schema.finance_booking.fund_id IS
    'References the fund of its account the booking belongs to. A transfer between two funds of one account is a pair of bookings on that account.';

-- Invoices are documents of their own kind: kept in the document store, but shown only to the people who read the account they belong to, with what was owed, to whom and whether it is paid.

ALTER TABLE ember_schema.member_document
    ADD COLUMN kind TEXT NOT NULL DEFAULT 'GENERAL' CHECK (kind IN ('GENERAL', 'INVOICE'));

COMMENT ON COLUMN ember_schema.member_document.kind IS
    'What the document is: GENERAL for the station''s paperwork, INVOICE for an invoice kept with the finances. Invoices are left out of every document list and opened through the finances only.';

CREATE TABLE ember_schema.finance_invoice
(
    id                SERIAL PRIMARY KEY,
    station_id        INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    document_id       INTEGER     NOT NULL UNIQUE REFERENCES ember_schema.member_document (id) ON DELETE CASCADE,
    direction         TEXT        NOT NULL CHECK (direction IN ('INCOMING', 'OUTGOING')),
    cancelled         BOOLEAN     NOT NULL DEFAULT FALSE,
    invoice_number    TEXT        NOT NULL DEFAULT '',
    invoice_date      DATE,
    vat_rate_permille INTEGER CHECK (vat_rate_permille IS NULL OR vat_rate_permille BETWEEN 0 AND 1000),
    vat_cents         BIGINT CHECK (vat_cents IS NULL OR vat_cents BETWEEN 0 AND 99999999999),
    note              TEXT        NOT NULL DEFAULT '',
    paid_copy         BOOLEAN     NOT NULL DEFAULT FALSE,
    created_by        INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_finance_invoice_station ON ember_schema.finance_invoice (station_id);

COMMENT ON TABLE ember_schema.finance_invoice IS
    'An invoice kept with a station''s finances: the document it is, its number, dates and VAT. What is owed, by whom, on which account and what was paid are kept on the claim the invoice owns, or, for an invoice issued for dues, on the dues'' claim it bills. It arrives in the inbox as a draft and is checked into an open invoice once its account, amount and category are known.';
COMMENT ON COLUMN ember_schema.finance_invoice.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_invoice.station_id IS 'References the station the invoice belongs to.';
COMMENT ON COLUMN ember_schema.finance_invoice.document_id IS 'References the document holding the invoice''s file, of the kind INVOICE.';
COMMENT ON COLUMN ember_schema.finance_invoice.cancelled IS 'Whether the invoice was cancelled. An invoice owning its claim lets the claim go with it; an issued invoice for dues only stops billing the dues'' claim, which stays owed and can be invoiced anew.';
COMMENT ON COLUMN ember_schema.finance_invoice.direction IS 'INCOMING for an invoice the station pays, OUTGOING for one it is paid on.';
COMMENT ON COLUMN ember_schema.finance_invoice.invoice_number IS 'The number printed on the invoice, empty when not entered.';
COMMENT ON COLUMN ember_schema.finance_invoice.invoice_date IS 'The day printed on the invoice, or NULL.';
COMMENT ON COLUMN ember_schema.finance_invoice.vat_rate_permille IS 'The VAT rate in tenths of a percent for reference, such as 190 for 19 percent, or NULL.';
COMMENT ON COLUMN ember_schema.finance_invoice.vat_cents IS 'The VAT contained in the gross amount in euro cents for reference, or NULL.';
COMMENT ON COLUMN ember_schema.finance_invoice.note IS 'Free text for the bookkeepers, empty when none.';
COMMENT ON COLUMN ember_schema.finance_invoice.paid_copy IS 'Whether a copy of its file with a paid stamp is kept beside the original and served in its place.';
COMMENT ON COLUMN ember_schema.finance_invoice.created_by IS 'References the member who put it in, NULL when it arrived by mail or the member is gone.';
COMMENT ON COLUMN ember_schema.finance_invoice.created_at IS 'When the invoice was put in.';
COMMENT ON COLUMN ember_schema.finance_invoice.updated_at IS 'When the invoice was last changed.';

-- A mail rule files into the documents, as before, or into the finance inbox, where each attachment it takes becomes an invoice with the direction, account and category the rule sets.

ALTER TABLE ember_schema.mail_rule
    ADD COLUMN target              TEXT    NOT NULL DEFAULT 'DOCUMENTS' CHECK (target IN ('DOCUMENTS', 'FINANCE_INBOX')),
    ADD COLUMN finance_direction   TEXT CHECK (finance_direction IN ('INCOMING', 'OUTGOING')),
    ADD COLUMN finance_account_id  INTEGER REFERENCES ember_schema.finance_account (id) ON DELETE SET NULL,
    ADD COLUMN finance_category_id INTEGER REFERENCES ember_schema.finance_category (id) ON DELETE SET NULL,
    ADD CONSTRAINT mail_rule_finance_target CHECK (
        (target = 'FINANCE_INBOX' AND finance_direction IS NOT NULL)
            OR (target = 'DOCUMENTS' AND finance_direction IS NULL AND finance_account_id IS NULL
                AND finance_category_id IS NULL));

COMMENT ON COLUMN ember_schema.mail_rule.target IS
    'Where the rule files what it takes: DOCUMENTS into the document store, FINANCE_INBOX into the finance inbox as invoices.';
COMMENT ON COLUMN ember_schema.mail_rule.finance_direction IS
    'INCOMING or OUTGOING, the direction every invoice the rule files is given. NULL for a rule filing into the documents.';
COMMENT ON COLUMN ember_schema.mail_rule.finance_account_id IS
    'References the account every invoice the rule files is put on while it is usable, or NULL for none. NULL for a rule filing into the documents.';
COMMENT ON COLUMN ember_schema.mail_rule.finance_category_id IS
    'References the category every invoice the rule files is given while it is usable, or NULL for none. NULL for a rule filing into the documents.';

COMMENT ON COLUMN ember_schema.mail_import_entry.outcome
    IS 'IMPORTED, DUPLICATE, SENDER_NOT_ALLOWED, NO_RULE_MATCHED, TYPE_NOT_ALLOWED, TOO_LARGE, TOO_SMALL, NO_ATTACHMENT, QUOTA_EXCEEDED, AUTHENTICATION_FAILED, NO_SIGNATURE, SIGNATURE_NOT_ALIGNED, SIGNATURE_FAILED, MODULE_OFF or FAILED.';

ALTER TABLE ember_schema.mail_import_entry
    ADD COLUMN target TEXT NOT NULL DEFAULT 'DOCUMENTS' CHECK (target IN ('DOCUMENTS', 'FINANCE_INBOX', 'UNSORTED'));

COMMENT ON COLUMN ember_schema.mail_import_entry.target IS
    'Where the entry belongs when it was written: DOCUMENTS or FINANCE_INBOX after the rule that took the message, and for a message no rule took after the mailbox''s enabled rules, UNSORTED where they file into both. Decides who reads the entry, and stays when the rules are changed or removed.';

-- The same file can be both a document and an invoice of a station, so what is a duplicate is decided within one target.
DROP INDEX IF EXISTS ember_schema.idx_mail_import_entry_hash;
CREATE UNIQUE INDEX idx_mail_import_entry_hash
    ON ember_schema.mail_import_entry (station_id, target, content_hash)
    WHERE content_hash IS NOT NULL AND outcome = 'IMPORTED';

-- An invoice keeps what was read from its file as it arrived, the values of an e-invoice or of its payment code, which prefill it in the inbox and show where its values came from.

ALTER TABLE ember_schema.finance_invoice
    ADD COLUMN reading JSONB;

COMMENT ON COLUMN ember_schema.finance_invoice.reading IS
    'What was read from the invoice''s file as it arrived: the source (E_INVOICE or PAYMENT_CODE) with the invoice number, dates, gross amount, VAT, the name of whoever it is from or to, for an incoming invoice the IBAN and BIC, and the positions of an e-invoice (name, quantity, unit, unit price, net amount, VAT rate). NULL when nothing could be read. Prefills empty fields only and is never changed afterwards.';

-- A member asks for money they laid out back: the receipt is an incoming invoice, and paying the reimbursement is paying that invoice.

CREATE TABLE ember_schema.finance_reimbursement
(
    id            SERIAL PRIMARY KEY,
    station_id    INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    member_id     INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    invoice_id    INTEGER UNIQUE REFERENCES ember_schema.finance_invoice (id) ON DELETE SET NULL,
    account_id    INTEGER REFERENCES ember_schema.finance_account (id) ON DELETE SET NULL,
    fund_id       INTEGER REFERENCES ember_schema.finance_fund (id) ON DELETE SET NULL,
    assigned_at   TIMESTAMPTZ,
    description   TEXT        NOT NULL,
    amount_cents  BIGINT      NOT NULL CHECK (amount_cents BETWEEN 1 AND 99999999999),
    outcome       TEXT CHECK (outcome IN ('REJECTED', 'WITHDRAWN')),
    reject_reason TEXT        NOT NULL DEFAULT '',
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT finance_reimbursement_assignment CHECK (account_id IS NULL OR assigned_at IS NOT NULL)
);

CREATE INDEX idx_finance_reimbursement_station ON ember_schema.finance_reimbursement (station_id);
CREATE INDEX idx_finance_reimbursement_member ON ember_schema.finance_reimbursement (member_id) WHERE member_id IS NOT NULL;

COMMENT ON TABLE ember_schema.finance_reimbursement IS
    'A member asking for money they laid out for the station back. Its receipt is kept as an incoming invoice; while the reimbursement runs, the invoice''s status shows where it stands: in the inbox it is submitted, or assigned once an account and fund are set, open it is approved, paid it is paid.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.station_id IS 'References the station the money is asked from.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.member_id IS 'References the member who laid the money out and is paid back, NULL once the member is gone; a paid reimbursement is a booked record and stays.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.invoice_id IS 'References the invoice holding the receipt, NULL once a rejected or withdrawn reimbursement let its receipt go.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.account_id IS 'References the account the reimbursement was assigned to by whoever sorts reimbursements, NULL while it waits to be sorted. Its receipt waits in the inbox of this account until it is approved.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.fund_id IS 'References the fund of the assigned account the reimbursement is paid from, NULL while it waits to be sorted. Its bookkeepers handle it first.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.assigned_at IS 'When the reimbursement was last assigned to an account and fund, NULL while it waits to be sorted; kept when the account it was assigned to is removed.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.description IS 'What the money was laid out for, as the member wrote it.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.amount_cents IS 'The amount asked back in euro cents.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.outcome IS 'REJECTED or WITHDRAWN once the reimbursement ended without being paid, NULL while it runs or once it is paid.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.reject_reason IS 'Why a rejected reimbursement was rejected, for the member; empty otherwise.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.created_at IS 'When the member filed it.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.updated_at IS 'When it was last changed.';

-- Membership dues: a plan sets what the members owe for a year, one entry per member keeps what each owes and has paid.

CREATE TABLE ember_schema.finance_dues_plan
(
    id                SERIAL PRIMARY KEY,
    station_id        INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    account_id        INTEGER REFERENCES ember_schema.finance_account (id),
    category_id       INTEGER REFERENCES ember_schema.finance_category (id),
    name              TEXT        NOT NULL,
    year              INTEGER     NOT NULL CHECK (year BETWEEN 1900 AND 2200),
    amount_cents      BIGINT      NOT NULL CHECK (amount_cents BETWEEN 1 AND 99999999999),
    due_on            DATE        NOT NULL,
    members_raise     BOOLEAN     NOT NULL DEFAULT FALSE,
    overdue_sent_at   TIMESTAMPTZ,
    source_event_id   INTEGER REFERENCES ember_schema.station_event (id) ON DELETE SET NULL,
    source_event_date DATE,
    created_by        INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_finance_dues_plan_station ON ember_schema.finance_dues_plan (station_id);
CREATE INDEX idx_finance_dues_plan_account ON ember_schema.finance_dues_plan (account_id);
CREATE INDEX idx_finance_dues_plan_category ON ember_schema.finance_dues_plan (category_id);

COMMENT ON TABLE ember_schema.finance_dues_plan IS
    'What the members owe as dues for one year, paid into one account. Creating the plan creates one entry per member it takes in.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.station_id IS 'References the station that collects the dues.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.account_id IS 'References the account the dues are paid into; its holder is who the members owe. An account with a plan is archived rather than removed; the key is checked at the end of the statement, so a station leaving takes both together.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.category_id IS 'References the category of income the payments are booked on. A category with a plan cannot be removed.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.name IS 'What the plan is called, such as the membership fee of a year; it is also the default purpose of a payment.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.year IS 'The year the dues are for.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.amount_cents IS 'What a member owes in euro cents where none of the rates matches their groups or tags.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.due_on IS 'The day the dues are due.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.members_raise IS 'Whether a member may set the amount of their own open dues higher, never below what the plan asks of them.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.overdue_sent_at IS 'When the members still owing were reminded once after the due date, for a period of a standing fee; NULL while they were not, and for a plan of its own, which sends no such reminder.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.source_event_id IS 'References the appointment whose accepted sign-ups the plan follows as a payment request, or NULL for a plan of its own payers. NULL again once the appointment is removed; the entries stay.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.source_event_date IS 'The date of that appointment whose sign-ups the plan follows, NULL where it follows none.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.created_by IS 'References the member who set the plan up, NULL when unknown.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.created_at IS 'When the plan was set up.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.updated_at IS 'When the plan was last changed.';

CREATE TABLE ember_schema.finance_dues_rate
(
    plan_id      INTEGER NOT NULL REFERENCES ember_schema.finance_dues_plan (id) ON DELETE CASCADE,
    group_id     INTEGER REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id       INTEGER REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    amount_cents BIGINT  NOT NULL CHECK (amount_cents BETWEEN 1 AND 99999999999),
    CHECK (num_nonnulls(group_id, tag_id) = 1),
    UNIQUE (plan_id, group_id),
    UNIQUE (plan_id, tag_id)
);

CREATE INDEX idx_finance_dues_rate_group ON ember_schema.finance_dues_rate (group_id) WHERE group_id IS NOT NULL;
CREATE INDEX idx_finance_dues_rate_tag ON ember_schema.finance_dues_rate (tag_id) WHERE tag_id IS NOT NULL;

COMMENT ON TABLE ember_schema.finance_dues_rate IS
    'A different amount a dues plan sets for the members of a group or the carriers of a tag, such as the youth members. A member matching several rates owes the lowest of them, one matching none the plan''s amount.';
COMMENT ON COLUMN ember_schema.finance_dues_rate.plan_id IS 'References the plan the rate belongs to.';
COMMENT ON COLUMN ember_schema.finance_dues_rate.group_id IS 'References the group whose members owe the rate. Exactly one of group_id and tag_id is set.';
COMMENT ON COLUMN ember_schema.finance_dues_rate.tag_id IS 'References the tag whose carriers owe the rate. Exactly one of group_id and tag_id is set.';
COMMENT ON COLUMN ember_schema.finance_dues_rate.amount_cents IS 'What the members of the group or the carriers of the tag owe in euro cents.';

CREATE TABLE ember_schema.finance_dues_entry
(
    id            SERIAL PRIMARY KEY,
    plan_id       INTEGER     NOT NULL REFERENCES ember_schema.finance_dues_plan (id) ON DELETE CASCADE,
    member_id     INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    member_name   TEXT        NOT NULL,
    minimum_cents BIGINT      NOT NULL CHECK (minimum_cents BETWEEN 1 AND 99999999999),
    amount_set    BOOLEAN     NOT NULL DEFAULT FALSE,
    left_on       DATE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (plan_id, member_id)
);

CREATE INDEX idx_finance_dues_plan_source_event ON ember_schema.finance_dues_plan (source_event_id) WHERE source_event_id IS NOT NULL;
CREATE INDEX idx_finance_dues_entry_member ON ember_schema.finance_dues_entry (member_id) WHERE member_id IS NOT NULL;

COMMENT ON TABLE ember_schema.finance_dues_entry IS
    'What one member owes under a dues plan. The amount, the reference, the payments and whether the dues were let go are kept on the claim the entry owns; the entry keeps the least the member owes and when they left.';
COMMENT ON COLUMN ember_schema.finance_dues_entry.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_dues_entry.plan_id IS 'References the plan the dues are owed under. A plan with payments cannot be removed.';
COMMENT ON COLUMN ember_schema.finance_dues_entry.member_id IS 'References the member who owes the dues, NULL once the member is gone; the entry is kept with the payments booked on it.';
COMMENT ON COLUMN ember_schema.finance_dues_entry.member_name IS 'The member''s official name as it was when the entry was made, so the entry stays readable once the member is gone.';
COMMENT ON COLUMN ember_schema.finance_dues_entry.minimum_cents IS 'The least the member owes, in euro cents: the plan''s amount for them or what was set by hand. The planning counts this amount; a member may choose to pay more where the plan allows it.';
COMMENT ON COLUMN ember_schema.finance_dues_entry.amount_set IS 'Whether the amount was set by hand for this member, which a change of the plan''s amounts leaves as it is.';
COMMENT ON COLUMN ember_schema.finance_dues_entry.left_on IS 'The day the member left the payers of the standing fee whose period the entry is in, NULL while they belong to them. Dues without payments are let go then; dues with payments stay for the bookkeepers. Cleared when the member comes back.';
COMMENT ON COLUMN ember_schema.finance_dues_entry.created_at IS 'When the entry was made.';
COMMENT ON COLUMN ember_schema.finance_dues_entry.updated_at IS 'When the entry was last changed.';


-- Closing a financial year of an account keeps the balance the bookkeeper counted, and reopening a closed year is recorded with its reason.

ALTER TABLE ember_schema.finance_closed_year
    ADD COLUMN counted_cents BIGINT;

COMMENT ON COLUMN ember_schema.finance_closed_year.counted_cents IS
    'The balance at the end of the year the bookkeeper read off the statement or counted in the cash box, equal to the ledger when the year was closed. NULL for a year closed without one.';

CREATE TABLE ember_schema.finance_year_reopening
(
    id          SERIAL PRIMARY KEY,
    account_id  INTEGER     NOT NULL REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    year        INTEGER     NOT NULL,
    closed_at   TIMESTAMPTZ NOT NULL,
    closed_by   INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    reopened_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    reopened_by INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    reason      TEXT        NOT NULL
);

CREATE INDEX idx_finance_year_reopening_account ON ember_schema.finance_year_reopening (account_id, year);

COMMENT ON TABLE ember_schema.finance_year_reopening IS
    'A closed financial year of an account that was opened again: when it had been closed and by whom, who reopened it, when and why.';
COMMENT ON COLUMN ember_schema.finance_year_reopening.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_year_reopening.account_id IS 'References the account whose year was reopened.';
COMMENT ON COLUMN ember_schema.finance_year_reopening.year IS 'The financial year, named after the calendar year it starts in.';
COMMENT ON COLUMN ember_schema.finance_year_reopening.closed_at IS 'When the year had been closed.';
COMMENT ON COLUMN ember_schema.finance_year_reopening.closed_by IS 'References the member who had closed it, NULL when unknown or gone.';
COMMENT ON COLUMN ember_schema.finance_year_reopening.reopened_at IS 'When the year was reopened.';
COMMENT ON COLUMN ember_schema.finance_year_reopening.reopened_by IS 'References the member who reopened it, NULL when unknown or gone.';
COMMENT ON COLUMN ember_schema.finance_year_reopening.reason IS 'Why the year was reopened, as the person reopening it gave it.';

-- Bank statements are read from files a bookkeeper downloaded from the bank. Their lines wait for review, and every confirmed line stays as the record that keeps the same line from being imported twice.

CREATE TABLE ember_schema.finance_statement_format
(
    account_id INTEGER     PRIMARY KEY REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    preset     TEXT,
    mapping    TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (preset IS NOT NULL OR mapping IS NOT NULL)
);

COMMENT ON TABLE ember_schema.finance_statement_format IS
    'How the CSV statements of an account are read, as last chosen for it: a bank''s known layout or columns named by hand.';
COMMENT ON COLUMN ember_schema.finance_statement_format.account_id IS 'References the account the statements belong to.';
COMMENT ON COLUMN ember_schema.finance_statement_format.preset IS 'The known layout of a bank, such as SPARKASSE, or NULL when the columns are named by hand.';
COMMENT ON COLUMN ember_schema.finance_statement_format.mapping IS 'The columns named by hand as a JSON object: delimiter, the columns of the day, the amount, its direction, the purpose, the names, the IBAN, the bank reference and the currency, and the date pattern. NULL for a known layout.';
COMMENT ON COLUMN ember_schema.finance_statement_format.updated_at IS 'When the layout was last chosen.';

CREATE TABLE ember_schema.finance_statement
(
    id           SERIAL PRIMARY KEY,
    station_id   INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    account_id   INTEGER     NOT NULL REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    file_name    TEXT        NOT NULL DEFAULT '',
    format       TEXT        NOT NULL CHECK (format IN ('CAMT053', 'CSV')),
    status       TEXT        NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'DONE')),
    known_lines  INTEGER     NOT NULL DEFAULT 0 CHECK (known_lines >= 0),
    created_by   INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at TIMESTAMPTZ,
    CHECK ((status = 'DONE') = (completed_at IS NOT NULL))
);

CREATE INDEX idx_finance_statement_account ON ember_schema.finance_statement (account_id, status);

COMMENT ON TABLE ember_schema.finance_statement IS
    'A bank statement file read for one account. Its lines wait for review while it is open; it is done once every line is confirmed.';
COMMENT ON COLUMN ember_schema.finance_statement.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_statement.station_id IS 'References the station whose account the statement is for.';
COMMENT ON COLUMN ember_schema.finance_statement.account_id IS 'References the account the statement is for.';
COMMENT ON COLUMN ember_schema.finance_statement.file_name IS 'The name the file was uploaded under, empty when it had none.';
COMMENT ON COLUMN ember_schema.finance_statement.format IS 'CAMT053 for the XML statement every German bank offers, CSV for a table.';
COMMENT ON COLUMN ember_schema.finance_statement.status IS 'OPEN while lines wait for review, DONE once every line is confirmed.';
COMMENT ON COLUMN ember_schema.finance_statement.known_lines IS 'How many lines of the file were left out because the same lines were imported before.';
COMMENT ON COLUMN ember_schema.finance_statement.created_by IS 'References the member who uploaded it, NULL when unknown or read by the people of a partner station.';
COMMENT ON COLUMN ember_schema.finance_statement.created_at IS 'When the file was uploaded.';
COMMENT ON COLUMN ember_schema.finance_statement.completed_at IS 'When the last line was confirmed, set exactly while it is done.';

CREATE TABLE ember_schema.finance_statement_line
(
    id                SERIAL PRIMARY KEY,
    statement_id      INTEGER NOT NULL REFERENCES ember_schema.finance_statement (id) ON DELETE CASCADE,
    account_id        INTEGER NOT NULL REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    position          INTEGER NOT NULL,
    booked_on         DATE    NOT NULL,
    amount_cents      BIGINT  NOT NULL CHECK (amount_cents <> 0 AND abs(amount_cents) <= 99999999999),
    purpose           TEXT    NOT NULL DEFAULT '',
    counterparty_name TEXT    NOT NULL DEFAULT '',
    counterparty_iban TEXT,
    bank_reference    TEXT    NOT NULL DEFAULT '',
    fingerprint       TEXT    NOT NULL,
    outcome           TEXT CHECK (outcome IN ('BOOKED', 'LINKED', 'SETTLED', 'IGNORED')),
    booking_id        INTEGER REFERENCES ember_schema.finance_booking (id) ON DELETE SET NULL,
    by_reference      BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (statement_id, position),
    CHECK (outcome IS NOT NULL OR booking_id IS NULL)
);

CREATE UNIQUE INDEX idx_finance_statement_line_known
    ON ember_schema.finance_statement_line (account_id, fingerprint) WHERE outcome IS NOT NULL;
CREATE UNIQUE INDEX idx_finance_statement_line_booking
    ON ember_schema.finance_statement_line (booking_id) WHERE booking_id IS NOT NULL;

COMMENT ON TABLE ember_schema.finance_statement_line IS
    'One line of a bank statement: money that moved on the account as the bank lists it. It waits for review until it is booked, matched to a booking already there, used to pay an invoice or ignored; after that it stays, so the same line in a later file is recognised.';
COMMENT ON COLUMN ember_schema.finance_statement_line.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_statement_line.statement_id IS 'References the statement the line was read from.';
COMMENT ON COLUMN ember_schema.finance_statement_line.account_id IS 'References the account the money moved on, the statement''s account.';
COMMENT ON COLUMN ember_schema.finance_statement_line.position IS 'The place of the line in its file, counted from 0.';
COMMENT ON COLUMN ember_schema.finance_statement_line.booked_on IS 'The day the bank booked the money.';
COMMENT ON COLUMN ember_schema.finance_statement_line.amount_cents IS 'The amount in euro cents: above zero for money coming in, below zero for money going out.';
COMMENT ON COLUMN ember_schema.finance_statement_line.purpose IS 'The purpose text as the bank lists it, empty when there is none.';
COMMENT ON COLUMN ember_schema.finance_statement_line.counterparty_name IS 'The name of whoever paid or was paid as the bank lists it, empty when there is none.';
COMMENT ON COLUMN ember_schema.finance_statement_line.counterparty_iban IS 'The IBAN of whoever paid or was paid as the bank lists it, or NULL.';
COMMENT ON COLUMN ember_schema.finance_statement_line.bank_reference IS 'The reference the bank or the payer gave the line, empty when there is none.';
COMMENT ON COLUMN ember_schema.finance_statement_line.fingerprint IS 'The day, amount, purpose, bank reference and other party (IBAN, or name without one) of the line together with how often the same came before it in its file, which recognises the line in a later file.';
COMMENT ON COLUMN ember_schema.finance_statement_line.outcome IS 'NULL while it waits for review; BOOKED when a booking was made from it, LINKED when it was matched to a booking already there, SETTLED when it paid a claim (an invoice, dues or a partner station''s dues copied here), IGNORED when it was left out on purpose. A line whose booking is removed waits for review again.';
COMMENT ON COLUMN ember_schema.finance_statement_line.booking_id IS 'References the booking the line was booked as, matched to or paid an invoice or dues with; NULL while it waits or when it was ignored.';
COMMENT ON COLUMN ember_schema.finance_statement_line.by_reference IS 'Whether the line was booked on import because it carries the reference of the dues it paid; cleared when its booking is removed and the line is open again.';

CREATE OR REPLACE FUNCTION ember_schema.finance_statement_line_reopen() RETURNS TRIGGER AS
$$
BEGIN
    IF OLD.booking_id IS NOT NULL AND NEW.booking_id IS NULL AND NEW.outcome IS DISTINCT FROM 'IGNORED' THEN
        NEW.outcome := NULL;
        NEW.by_reference := FALSE;
        UPDATE ember_schema.finance_statement
        SET status       = 'OPEN',
            completed_at = NULL
        WHERE id = NEW.statement_id
          AND status = 'DONE';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

COMMENT ON FUNCTION ember_schema.finance_statement_line_reopen() IS
    'Opens a confirmed statement line again once the booking it was booked as, matched to or paid with is removed, and its statement with it, so the line is reviewed again.';

CREATE TRIGGER finance_statement_line_reopen
    BEFORE UPDATE OF booking_id
    ON ember_schema.finance_statement_line
    FOR EACH ROW
EXECUTE FUNCTION ember_schema.finance_statement_line_reopen();

-- Outgoing documents: invoices and donation receipts drawn from document templates, numbered per holder, kind and year.

ALTER TABLE ember_schema.document_template
    ADD COLUMN finance_kind TEXT CHECK (finance_kind IN ('INVOICE', 'DONATION_RECEIPT', 'COLLECTIVE_RECEIPT'));

CREATE UNIQUE INDEX idx_document_template_finance_kind
    ON ember_schema.document_template (station_id, finance_kind)
    WHERE finance_kind IS NOT NULL AND archived_at IS NULL;

COMMENT ON COLUMN ember_schema.document_template.finance_kind IS
    'Which outgoing finance document the template draws: INVOICE, DONATION_RECEIPT or COLLECTIVE_RECEIPT; NULL for a template of member documents. A station has at most one template in use per kind, which every document of that kind is drawn from. A finance template is never offered for members, self service or appointments and carries no signatures.';

CREATE TABLE ember_schema.finance_document_counter
(
    holder_id   INTEGER NOT NULL REFERENCES ember_schema.finance_holder (id) ON DELETE CASCADE,
    kind        TEXT    NOT NULL CHECK (kind IN ('INVOICE', 'DONATION_RECEIPT', 'COLLECTIVE_RECEIPT')),
    year        INTEGER NOT NULL,
    last_number INTEGER NOT NULL,
    PRIMARY KEY (holder_id, kind, year)
);

COMMENT ON TABLE ember_schema.finance_document_counter IS
    'The last number handed out per holder, kind of document and year. A number handed out stays used, also when its document is cancelled.';
COMMENT ON COLUMN ember_schema.finance_document_counter.holder_id IS 'References the holder the numbers belong to.';
COMMENT ON COLUMN ember_schema.finance_document_counter.kind IS 'The kind of document numbered: INVOICE, DONATION_RECEIPT or COLLECTIVE_RECEIPT. Both kinds of receipt share one series.';
COMMENT ON COLUMN ember_schema.finance_document_counter.year IS 'The calendar year the documents are issued in.';
COMMENT ON COLUMN ember_schema.finance_document_counter.last_number IS 'The last number handed out.';

CREATE TABLE ember_schema.finance_document
(
    id                SERIAL PRIMARY KEY,
    station_id        INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    holder_id         INTEGER     NOT NULL REFERENCES ember_schema.finance_holder (id) ON DELETE CASCADE,
    kind              TEXT        NOT NULL CHECK (kind IN ('INVOICE', 'DONATION_RECEIPT', 'COLLECTIVE_RECEIPT')),
    year              INTEGER     NOT NULL,
    number            INTEGER     NOT NULL,
    reference         TEXT        NOT NULL,
    document_id       INTEGER     NOT NULL UNIQUE REFERENCES ember_schema.member_document (id) DEFERRABLE INITIALLY DEFERRED,
    invoice_id        INTEGER UNIQUE REFERENCES ember_schema.finance_invoice (id) ON DELETE SET NULL,
    member_id         INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    counterparty_id   INTEGER REFERENCES ember_schema.finance_counterparty (id) ON DELETE SET NULL,
    recipient_name    TEXT        NOT NULL,
    recipient_address TEXT        NOT NULL DEFAULT '',
    recipient_email   TEXT        NOT NULL DEFAULT '',
    amount_cents      BIGINT      NOT NULL CHECK (amount_cents BETWEEN 1 AND 99999999999),
    issued_on         DATE        NOT NULL,
    purpose           TEXT        NOT NULL DEFAULT '',
    template_id       INTEGER REFERENCES ember_schema.document_template (id) ON DELETE SET NULL,
    created_by        INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (holder_id, kind, year, number),
    CHECK (counterparty_id IS NULL OR member_id IS NULL)
);

CREATE INDEX idx_finance_document_station ON ember_schema.finance_document (station_id);
CREATE INDEX idx_finance_document_member ON ember_schema.finance_document (member_id) WHERE member_id IS NOT NULL;
CREATE INDEX idx_finance_document_counterparty ON ember_schema.finance_document (counterparty_id) WHERE counterparty_id IS NOT NULL;

COMMENT ON TABLE ember_schema.finance_document IS
    'An invoice or a donation receipt a holder issued, drawn from a document template and filed as a document of kind INVOICE. An invoice is also an outgoing invoice that stays open until a booking settles it; a receipt confirms bookings that already happened. The holder and the file are kept: these are booked records for ten years.';
COMMENT ON COLUMN ember_schema.finance_document.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_document.station_id IS 'References the station that keeps the document.';
COMMENT ON COLUMN ember_schema.finance_document.holder_id IS 'References the holder that issued it. A holder with documents is never removed; only a station leaving takes both together.';
COMMENT ON COLUMN ember_schema.finance_document.kind IS 'INVOICE, DONATION_RECEIPT for one donation or COLLECTIVE_RECEIPT for all donations of one donor in a year.';
COMMENT ON COLUMN ember_schema.finance_document.year IS 'The calendar year its number belongs to.';
COMMENT ON COLUMN ember_schema.finance_document.number IS 'Its running number within holder, kind and year, handed out by finance_document_counter and never reused.';
COMMENT ON COLUMN ember_schema.finance_document.reference IS 'The number as printed, such as RE-2026-0012 or SP-2026-0007.';
COMMENT ON COLUMN ember_schema.finance_document.document_id IS 'References the stored PDF, a document of kind INVOICE that is never removed while the document exists; only a station leaving takes both together.';
COMMENT ON COLUMN ember_schema.finance_document.invoice_id IS 'References the outgoing invoice an INVOICE document is, NULL for a receipt.';
COMMENT ON COLUMN ember_schema.finance_document.member_id IS 'References the member it is addressed to, or NULL.';
COMMENT ON COLUMN ember_schema.finance_document.counterparty_id IS 'References the address book entry it is addressed to, or NULL.';
COMMENT ON COLUMN ember_schema.finance_document.recipient_name IS 'The name it is addressed to, as printed.';
COMMENT ON COLUMN ember_schema.finance_document.recipient_address IS 'The postal address it is addressed to, as printed; empty when none was given.';
COMMENT ON COLUMN ember_schema.finance_document.recipient_email IS 'The e-mail address it is sent to by default; empty when none is known.';
COMMENT ON COLUMN ember_schema.finance_document.amount_cents IS 'The amount it states in euro cents: what is owed for an invoice, what was donated for a receipt.';
COMMENT ON COLUMN ember_schema.finance_document.issued_on IS 'The day it was issued.';
COMMENT ON COLUMN ember_schema.finance_document.purpose IS 'What it is for, as printed.';
COMMENT ON COLUMN ember_schema.finance_document.template_id IS 'References the template it was drawn from, NULL once the template is gone.';
COMMENT ON COLUMN ember_schema.finance_document.created_by IS 'References the member who issued it, NULL when unknown.';
COMMENT ON COLUMN ember_schema.finance_document.created_at IS 'When it was issued.';

CREATE TABLE ember_schema.finance_document_booking
(
    document_id INTEGER NOT NULL REFERENCES ember_schema.finance_document (id) ON DELETE CASCADE,
    booking_id  INTEGER NOT NULL UNIQUE REFERENCES ember_schema.finance_booking (id) DEFERRABLE INITIALLY DEFERRED,
    PRIMARY KEY (document_id, booking_id)
);

COMMENT ON TABLE ember_schema.finance_document_booking IS
    'The donation bookings a receipt confirms. A booking a receipt confirms is neither changed nor removed.';
COMMENT ON COLUMN ember_schema.finance_document_booking.document_id IS 'References the receipt.';
COMMENT ON COLUMN ember_schema.finance_document_booking.booking_id IS 'References a donation it confirms, which no other receipt confirms. A confirmed booking is neither changed nor removed; only a station leaving takes both together.';

CREATE TABLE ember_schema.finance_document_position
(
    document_id      INTEGER        NOT NULL REFERENCES ember_schema.finance_document (id) ON DELETE CASCADE,
    position         INTEGER        NOT NULL CHECK (position >= 1),
    text             TEXT           NOT NULL CHECK (length(text) BETWEEN 1 AND 200),
    quantity         NUMERIC(12, 3) NOT NULL CHECK (quantity > 0 AND quantity <= 1000000),
    unit             TEXT CHECK (length(unit) BETWEEN 1 AND 30),
    unit_price_cents BIGINT         NOT NULL CHECK (unit_price_cents BETWEEN 0 AND 99999999999),
    vat_rate         SMALLINT       NOT NULL CHECK (vat_rate IN (0, 7, 19)),
    PRIMARY KEY (document_id, position)
);

COMMENT ON TABLE ember_schema.finance_document_position IS
    'The positions an issued invoice charges, fixed with it. Each position is net; the invoice''s gross amount is the sum of the net amounts of its positions, each rounded to the cent, plus the VAT per rate, rounded half up on the net sum of that rate. That gross is the amount of the document and of its outgoing invoice, which is what is owed, paid and booked.';
COMMENT ON COLUMN ember_schema.finance_document_position.document_id IS 'References the issued invoice the position belongs to; a receipt has none.';
COMMENT ON COLUMN ember_schema.finance_document_position.position IS 'Its place on the invoice, counted from 1.';
COMMENT ON COLUMN ember_schema.finance_document_position.text IS 'What is charged, as printed.';
COMMENT ON COLUMN ember_schema.finance_document_position.quantity IS 'How many units are charged, above zero and with at most three decimals, such as 2.5 days.';
COMMENT ON COLUMN ember_schema.finance_document_position.unit IS 'What one unit is, such as Stück, Tag or Pauschal, or NULL for none.';
COMMENT ON COLUMN ember_schema.finance_document_position.unit_price_cents IS 'The net price of one unit in euro cents, zero for a position charged at nothing.';
COMMENT ON COLUMN ember_schema.finance_document_position.vat_rate IS 'The VAT rate on the position in percent: 0, 7 or 19.';

CREATE TABLE ember_schema.finance_document_mail
(
    id          SERIAL PRIMARY KEY,
    document_id INTEGER     NOT NULL REFERENCES ember_schema.finance_document (id) ON DELETE CASCADE,
    sent_to     TEXT        NOT NULL,
    sent_by     INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    sent_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_finance_document_mail_document ON ember_schema.finance_document_mail (document_id);

COMMENT ON TABLE ember_schema.finance_document_mail IS 'When an outgoing finance document was mailed, and to whom.';
COMMENT ON COLUMN ember_schema.finance_document_mail.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_document_mail.document_id IS 'References the document that was mailed.';
COMMENT ON COLUMN ember_schema.finance_document_mail.sent_to IS 'The e-mail address it went to.';
COMMENT ON COLUMN ember_schema.finance_document_mail.sent_by IS 'References the member who sent it, NULL when unknown.';
COMMENT ON COLUMN ember_schema.finance_document_mail.sent_at IS 'When it was handed to the station''s outgoing mail.';

ALTER TABLE ember_schema.checklist_column
    ADD COLUMN dues_plan_id INTEGER REFERENCES ember_schema.finance_dues_plan (id) ON DELETE SET NULL,
    ADD COLUMN fee_tie_cleared BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN ember_schema.checklist_column.dues_plan_id IS
    'References the dues plan, such as the fee of the appointment the checklist follows, whose payments tick the column: a row is ticked once its member paid in full, and nobody ticks it by hand. NULL for a column ticked by hand.';
COMMENT ON COLUMN ember_schema.checklist_column.fee_tie_cleared IS
    'Whether the column lost its tie to a dues plan because the checklist was pointed at another appointment date or at its filter, so the column shows that it no longer follows a fee. Cleared once the column is tied or untied by hand.';

-- Budgets, dues plans and invoices on an account belong to one of its funds, so each holder plans, collects and pays its own money.
ALTER TABLE ember_schema.finance_budget
    ADD COLUMN fund_id INTEGER REFERENCES ember_schema.finance_fund (id) ON DELETE RESTRICT,
    ADD CONSTRAINT finance_budget_fund_of_account CHECK (account_id IS NULL OR fund_id IS NOT NULL);

CREATE INDEX idx_finance_budget_fund ON ember_schema.finance_budget (fund_id) WHERE fund_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.finance_budget.fund_id IS
    'References the fund of the account the budget is kept for, whose bookings it counts. NULL exactly for a budget of no account.';

ALTER TABLE ember_schema.finance_dues_plan
    ADD COLUMN fund_id INTEGER REFERENCES ember_schema.finance_fund (id) ON DELETE RESTRICT,
    ADD CONSTRAINT finance_dues_plan_fund_of_account CHECK (account_id IS NULL OR fund_id IS NOT NULL);

CREATE INDEX idx_finance_dues_plan_fund ON ember_schema.finance_dues_plan (fund_id) WHERE fund_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.finance_dues_plan.fund_id IS
    'References the fund of the account the dues are paid into, which their payments are booked on. NULL exactly for a plan collected on a partner''s account.';

-- An account can be shared with a federated partner station, as viewer or manager, and the partner names which of its own people read or keep its books. A budget can be given to a partner station, whose people then own it. Every write a partner makes is recorded with the partner and the person.

ALTER TABLE ember_schema.finance_account
    ADD COLUMN uid UUID NOT NULL DEFAULT gen_random_uuid();

CREATE UNIQUE INDEX idx_finance_account_station_uid ON ember_schema.finance_account (station_id, uid);

COMMENT ON COLUMN ember_schema.finance_account.uid IS 'The public identity of the account, by which partner stations it is shared with name it; unique within its station, so a station moving on one database keeps the identities its partners know.';

CREATE TABLE ember_schema.finance_account_share
(
    account_id INTEGER     NOT NULL REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    partner_id INTEGER     NOT NULL REFERENCES ember_schema.federation_partner (id) ON DELETE CASCADE,
    level      TEXT        NOT NULL CHECK (level IN ('VIEWER', 'MANAGER')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (account_id, partner_id)
);

CREATE INDEX idx_finance_account_share_partner ON ember_schema.finance_account_share (partner_id);

COMMENT ON TABLE ember_schema.finance_account_share IS
    'An account the keeping station shares with a federated partner station. The partner decides which of its people get the access; the keeping station sees the partner, not the people.';
COMMENT ON COLUMN ember_schema.finance_account_share.account_id IS 'References the shared account.';
COMMENT ON COLUMN ember_schema.finance_account_share.partner_id IS 'References the keeping station''s partner row of the station the account is shared with.';
COMMENT ON COLUMN ember_schema.finance_account_share.level IS 'VIEWER lets the partner''s people read the account, MANAGER also keep its books.';
COMMENT ON COLUMN ember_schema.finance_account_share.created_at IS 'When the account was shared.';

CREATE TABLE ember_schema.finance_fund_share
(
    fund_id    INTEGER     NOT NULL REFERENCES ember_schema.finance_fund (id) ON DELETE CASCADE,
    partner_id INTEGER     NOT NULL REFERENCES ember_schema.federation_partner (id) ON DELETE CASCADE,
    level      TEXT        NOT NULL CHECK (level IN ('VIEWER', 'MANAGER')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (fund_id, partner_id)
);

CREATE INDEX idx_finance_fund_share_partner ON ember_schema.finance_fund_share (partner_id);

COMMENT ON TABLE ember_schema.finance_fund_share IS
    'A fund of a split account shared with a federated partner station, to read or to keep its books. The partner reaches that fund only: its balance, bookings, invoices, dues and budgets, never the rest of the account.';
COMMENT ON COLUMN ember_schema.finance_fund_share.fund_id IS 'References the fund shared.';
COMMENT ON COLUMN ember_schema.finance_fund_share.partner_id IS 'References the partner station it is shared with.';
COMMENT ON COLUMN ember_schema.finance_fund_share.level IS 'VIEWER to read the fund, MANAGER to keep its books as well.';
COMMENT ON COLUMN ember_schema.finance_fund_share.created_at IS 'When the fund was shared.';

CREATE TABLE ember_schema.finance_budget_partner
(
    budget_id  INTEGER     NOT NULL REFERENCES ember_schema.finance_budget (id) ON DELETE CASCADE,
    partner_id INTEGER     NOT NULL REFERENCES ember_schema.federation_partner (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (budget_id, partner_id)
);

CREATE INDEX idx_finance_budget_partner_partner ON ember_schema.finance_budget_partner (partner_id);

COMMENT ON TABLE ember_schema.finance_budget_partner IS
    'A budget given to a federated partner station: the people the partner names own it and look after everything below it.';
COMMENT ON COLUMN ember_schema.finance_budget_partner.budget_id IS 'References the budget given.';
COMMENT ON COLUMN ember_schema.finance_budget_partner.partner_id IS 'References the giving station''s partner row of the station the budget is given to.';
COMMENT ON COLUMN ember_schema.finance_budget_partner.created_at IS 'When the budget was given.';

CREATE TABLE ember_schema.finance_partner_account
(
    id                          SERIAL PRIMARY KEY,
    station_id                  INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    partner_id                  INTEGER     NOT NULL REFERENCES ember_schema.federation_partner (id) ON DELETE CASCADE,
    remote_uid                  UUID        NOT NULL,
    name                        TEXT        NOT NULL DEFAULT '',
    level                       TEXT        NOT NULL CHECK (level IN ('VIEWER', 'MANAGER')),
    bookkeeper_restriction_mode TEXT        NOT NULL DEFAULT 'AND' CHECK (bookkeeper_restriction_mode IN ('AND', 'OR')),
    viewer_restriction_mode     TEXT        NOT NULL DEFAULT 'AND' CHECK (viewer_restriction_mode IN ('AND', 'OR')),
    seen_at                     TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (partner_id, remote_uid)
);

CREATE INDEX idx_finance_partner_account_station ON ember_schema.finance_partner_account (station_id);

COMMENT ON TABLE ember_schema.finance_partner_account IS
    'An account a federated partner station shares with this station, or one fund of an account shared on its own, as last seen. Who of this station reads it or keeps its books is held in the two restriction tables beside it; naming nobody gives nobody access.';
COMMENT ON COLUMN ember_schema.finance_partner_account.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_partner_account.station_id IS 'References the station the account is shared with.';
COMMENT ON COLUMN ember_schema.finance_partner_account.partner_id IS 'References this station''s partner row of the station keeping the account.';
COMMENT ON COLUMN ember_schema.finance_partner_account.remote_uid IS 'The public identity of the account at the keeping station, or of the fund where only a fund is shared.';
COMMENT ON COLUMN ember_schema.finance_partner_account.name IS 'The name of the account as the keeping station last named it, followed by the name of the fund where only a fund is shared.';
COMMENT ON COLUMN ember_schema.finance_partner_account.level IS 'VIEWER when the keeping station lets this station read the account or fund, MANAGER when also keep its books.';
COMMENT ON COLUMN ember_schema.finance_partner_account.bookkeeper_restriction_mode IS 'How the bookkeeper restrictions combine: AND or OR.';
COMMENT ON COLUMN ember_schema.finance_partner_account.viewer_restriction_mode IS 'How the viewer restrictions combine: AND or OR.';
COMMENT ON COLUMN ember_schema.finance_partner_account.seen_at IS 'When the keeping station last listed the account as shared.';

CREATE TABLE ember_schema.finance_partner_account_bookkeeper_restriction
(
    id        SERIAL PRIMARY KEY,
    account_id INT NOT NULL REFERENCES ember_schema.finance_partner_account (id) ON DELETE CASCADE,
    user_type TEXT,
    group_id  INT REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id    INT REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    member_id INT REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    CHECK (num_nonnulls(user_type, group_id, tag_id, member_id) = 1)
);

CREATE INDEX idx_finance_partner_account_bookkeeper_restriction_account ON ember_schema.finance_partner_account_bookkeeper_restriction (account_id);

COMMENT ON TABLE ember_schema.finance_partner_account_bookkeeper_restriction IS
    'Who of this station keeps the books of an account a partner shares as manager. Empty means nobody.';
COMMENT ON COLUMN ember_schema.finance_partner_account_bookkeeper_restriction.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_partner_account_bookkeeper_restriction.account_id IS 'References the shared thing at the partner station.';
COMMENT ON COLUMN ember_schema.finance_partner_account_bookkeeper_restriction.user_type IS
    'Required user type. Exactly one of user_type/group_id/tag_id/member_id must be set.';
COMMENT ON COLUMN ember_schema.finance_partner_account_bookkeeper_restriction.group_id IS 'Required group membership.';
COMMENT ON COLUMN ember_schema.finance_partner_account_bookkeeper_restriction.tag_id IS 'Required tag.';
COMMENT ON COLUMN ember_schema.finance_partner_account_bookkeeper_restriction.member_id IS
    'Specific member (always OR-connected, bypasses AND/OR mode).';

CREATE TABLE ember_schema.finance_partner_account_viewer_restriction
(
    id        SERIAL PRIMARY KEY,
    account_id INT NOT NULL REFERENCES ember_schema.finance_partner_account (id) ON DELETE CASCADE,
    user_type TEXT,
    group_id  INT REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id    INT REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    member_id INT REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    CHECK (num_nonnulls(user_type, group_id, tag_id, member_id) = 1)
);

CREATE INDEX idx_finance_partner_account_viewer_restriction_account ON ember_schema.finance_partner_account_viewer_restriction (account_id);

COMMENT ON TABLE ember_schema.finance_partner_account_viewer_restriction IS
    'Who of this station reads an account a partner shares, without keeping its books. Empty means nobody beyond its bookkeepers.';
COMMENT ON COLUMN ember_schema.finance_partner_account_viewer_restriction.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_partner_account_viewer_restriction.account_id IS 'References the shared thing at the partner station.';
COMMENT ON COLUMN ember_schema.finance_partner_account_viewer_restriction.user_type IS
    'Required user type. Exactly one of user_type/group_id/tag_id/member_id must be set.';
COMMENT ON COLUMN ember_schema.finance_partner_account_viewer_restriction.group_id IS 'Required group membership.';
COMMENT ON COLUMN ember_schema.finance_partner_account_viewer_restriction.tag_id IS 'Required tag.';
COMMENT ON COLUMN ember_schema.finance_partner_account_viewer_restriction.member_id IS
    'Specific member (always OR-connected, bypasses AND/OR mode).';

CREATE TABLE ember_schema.finance_partner_budget
(
    id                     SERIAL PRIMARY KEY,
    station_id             INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    partner_id             INTEGER     NOT NULL REFERENCES ember_schema.federation_partner (id) ON DELETE CASCADE,
    remote_budget_id       INTEGER     NOT NULL,
    name                   TEXT        NOT NULL DEFAULT '',
    owner_restriction_mode TEXT        NOT NULL DEFAULT 'AND' CHECK (owner_restriction_mode IN ('AND', 'OR')),
    seen_at                TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (partner_id, remote_budget_id)
);

CREATE INDEX idx_finance_partner_budget_station ON ember_schema.finance_partner_budget (station_id);

COMMENT ON TABLE ember_schema.finance_partner_budget IS
    'A budget a federated partner station gives to this station, as last seen. Who of this station owns it is held in the restriction table beside it; naming nobody makes nobody its owner.';
COMMENT ON COLUMN ember_schema.finance_partner_budget.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_partner_budget.station_id IS 'References the station the budget is given to.';
COMMENT ON COLUMN ember_schema.finance_partner_budget.partner_id IS 'References this station''s partner row of the station keeping the budget.';
COMMENT ON COLUMN ember_schema.finance_partner_budget.remote_budget_id IS 'The id of the budget at the keeping station.';
COMMENT ON COLUMN ember_schema.finance_partner_budget.name IS 'The category and name of the budget as the keeping station last named them.';
COMMENT ON COLUMN ember_schema.finance_partner_budget.owner_restriction_mode IS 'How the owner restrictions combine: AND or OR.';
COMMENT ON COLUMN ember_schema.finance_partner_budget.seen_at IS 'When the keeping station last listed the budget as given.';

CREATE TABLE ember_schema.finance_partner_budget_owner_restriction
(
    id        SERIAL PRIMARY KEY,
    budget_id INT NOT NULL REFERENCES ember_schema.finance_partner_budget (id) ON DELETE CASCADE,
    user_type TEXT,
    group_id  INT REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id    INT REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    member_id INT REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    CHECK (num_nonnulls(user_type, group_id, tag_id, member_id) = 1)
);

CREATE INDEX idx_finance_partner_budget_owner_restriction_budget ON ember_schema.finance_partner_budget_owner_restriction (budget_id);

COMMENT ON TABLE ember_schema.finance_partner_budget_owner_restriction IS
    'Who of this station owns a budget a partner gives to it. Empty means nobody.';
COMMENT ON COLUMN ember_schema.finance_partner_budget_owner_restriction.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_partner_budget_owner_restriction.budget_id IS 'References the shared thing at the partner station.';
COMMENT ON COLUMN ember_schema.finance_partner_budget_owner_restriction.user_type IS
    'Required user type. Exactly one of user_type/group_id/tag_id/member_id must be set.';
COMMENT ON COLUMN ember_schema.finance_partner_budget_owner_restriction.group_id IS 'Required group membership.';
COMMENT ON COLUMN ember_schema.finance_partner_budget_owner_restriction.tag_id IS 'Required tag.';
COMMENT ON COLUMN ember_schema.finance_partner_budget_owner_restriction.member_id IS
    'Specific member (always OR-connected, bypasses AND/OR mode).';

CREATE TABLE ember_schema.finance_change
(
    id                  SERIAL PRIMARY KEY,
    station_id          INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    account_id          INTEGER REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    fund_id             INTEGER REFERENCES ember_schema.finance_fund (id) ON DELETE SET NULL,
    budget_id           INTEGER REFERENCES ember_schema.finance_budget (id) ON DELETE SET NULL,
    subject             TEXT        NOT NULL CHECK (subject IN ('STATEMENT', 'STATEMENT_LINE', 'BOOKING', 'CLAIM',
                                                               'INVOICE', 'REIMBURSEMENT', 'COUNTERPARTY',
                                                               'MEMBER_BANK', 'BUDGET', 'FUND', 'ACCOUNT', 'HOLDER',
                                                               'SHARE', 'CATEGORY')),
    subject_id          INTEGER,
    subject_member_id   INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    booking_year        INTEGER,
    booking_number      INTEGER,
    action              TEXT        NOT NULL CHECK (action IN ('CREATED', 'CHANGED', 'DELETED', 'PAID',
                                                              'PAYMENT_UNDONE', 'RELEASED', 'REOPENED', 'APPROVED',
                                                              'REJECTED', 'WITHDRAWN', 'CANCELLED', 'CONFIRMED',
                                                              'VIEWED', 'ASSIGNED', 'FORWARDED', 'RETURNED',
                                                              'RECALLED', 'UNMATCHED')),
    actor_kind          TEXT        NOT NULL CHECK (actor_kind IN ('MEMBER', 'PARTNER', 'SYSTEM')),
    actor_member_id     INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    actor_name          TEXT        NOT NULL DEFAULT '',
    partner_station_uid UUID,
    partner_name        TEXT        NOT NULL DEFAULT '',
    label               TEXT        NOT NULL DEFAULT '',
    before              JSONB,
    after               JSONB,
    happened_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK ((actor_kind = 'PARTNER') = (partner_station_uid IS NOT NULL)),
    CHECK ((booking_year IS NULL) = (booking_number IS NULL))
);

CREATE INDEX idx_finance_change_station ON ember_schema.finance_change (station_id, happened_at);
CREATE INDEX idx_finance_change_account ON ember_schema.finance_change (account_id, happened_at) WHERE account_id IS NOT NULL;
CREATE INDEX idx_finance_change_subject ON ember_schema.finance_change (subject, subject_id);
CREATE INDEX idx_finance_change_booking ON ember_schema.finance_change (account_id, booking_year, booking_number) WHERE booking_year IS NOT NULL;
CREATE INDEX idx_finance_change_member ON ember_schema.finance_change (subject_member_id) WHERE subject_member_id IS NOT NULL;
CREATE INDEX idx_finance_change_actor ON ember_schema.finance_change (actor_member_id) WHERE actor_member_id IS NOT NULL;

COMMENT ON TABLE ember_schema.finance_change IS
    'What was changed on a station''s finances, by whom and when: a member of the station, a person of a partner station as the partner reported them, or the system. Kept like the bookings it describes, so the books stay traceable; a deleted booking lives on here as a full copy. Reads of bank details by bookkeepers of a single fund are recorded as VIEWED and kept for two years only.';
COMMENT ON COLUMN ember_schema.finance_change.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_change.station_id IS 'References the station whose finances were changed.';
COMMENT ON COLUMN ember_schema.finance_change.account_id IS 'References the account the change was made on, NULL for one that concerns no account such as the address book; decides who reads the entry.';
COMMENT ON COLUMN ember_schema.finance_change.fund_id IS 'References the fund the change was made on, or NULL; decides who reads the entry together with the account.';
COMMENT ON COLUMN ember_schema.finance_change.budget_id IS 'References the budget the change was made on, or NULL.';
COMMENT ON COLUMN ember_schema.finance_change.subject IS 'What kind of thing was changed, such as BOOKING, INVOICE or MEMBER_BANK.';
COMMENT ON COLUMN ember_schema.finance_change.subject_id IS 'The id of the thing changed, kept after the thing is gone; NULL where it has none.';
COMMENT ON COLUMN ember_schema.finance_change.subject_member_id IS 'References the member the entry is about, such as the member whose bank details changed, for the personal data export; NULL once the member is gone.';
COMMENT ON COLUMN ember_schema.finance_change.booking_year IS 'The financial year of the booking an entry on a booking concerns, so a deleted booking can be found by its number; NULL for other entries.';
COMMENT ON COLUMN ember_schema.finance_change.booking_number IS 'The number of that booking within its account and year; NULL for other entries.';
COMMENT ON COLUMN ember_schema.finance_change.action IS 'What was done, such as CREATED, CHANGED, DELETED, PAID or VIEWED.';
COMMENT ON COLUMN ember_schema.finance_change.actor_kind IS 'Who acted: MEMBER for a member of this station, PARTNER for a person of a partner station, SYSTEM for work done on its own.';
COMMENT ON COLUMN ember_schema.finance_change.actor_member_id IS 'References the member who acted, NULL for a partner, the system or once the member is gone.';
COMMENT ON COLUMN ember_schema.finance_change.actor_name IS 'The name of whoever acted as it was then, as the partner reported it for a partner; the reason for work the system does. Kept under the bookkeeping duty.';
COMMENT ON COLUMN ember_schema.finance_change.partner_station_uid IS 'The public identity of the partner station whose person acted, set exactly for a partner.';
COMMENT ON COLUMN ember_schema.finance_change.partner_name IS 'The name of that partner station as it was then, empty for a member or the system.';
COMMENT ON COLUMN ember_schema.finance_change.label IS 'The thing changed as it read then, such as a booking''s number, amount and category, for the history list.';
COMMENT ON COLUMN ember_schema.finance_change.before IS 'The changed fields before the change as readable values with names, never member ids; a full copy for a deletion, NULL for a creation. IBANs are masked to their last four digits.';
COMMENT ON COLUMN ember_schema.finance_change.after IS 'The changed fields after the change as readable values with names, never member ids; NULL for a deletion. IBANs are masked to their last four digits.';
COMMENT ON COLUMN ember_schema.finance_change.happened_at IS 'When the change was made.';

-- A procurement keeps its own price and can name the incoming invoice it was bought on. One invoice may cover several procurements, which then share its amount.

ALTER TABLE ember_schema.equipment_procurement
    ADD COLUMN invoice_id  INTEGER REFERENCES ember_schema.finance_invoice (id) ON DELETE SET NULL,
    ADD COLUMN price_cents BIGINT CHECK (price_cents IS NULL OR price_cents BETWEEN 0 AND 99999999999),
    ADD COLUMN price_set   BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_equipment_procurement_invoice ON ember_schema.equipment_procurement (invoice_id) WHERE invoice_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.equipment_procurement.invoice_id IS
    'References the incoming invoice the procurement was bought on, NULL while none is named. Several procurements may name the same invoice; removing the invoice clears it.';
COMMENT ON COLUMN ember_schema.equipment_procurement.price_cents IS
    'What the procurement cost in euro cents, NULL while no price is known. Prefilled with an even share of its invoice''s gross amount and changeable by hand.';
COMMENT ON COLUMN ember_schema.equipment_procurement.price_set IS
    'Whether the price was set by hand. A price set by hand is kept when the invoice''s amount is shared out again; the other procurements of the invoice share what is left.';

ALTER TABLE ember_schema.finance_partner_account
    ADD COLUMN iban        TEXT,
    ADD COLUMN bic         TEXT,
    ADD COLUMN holder_name TEXT NOT NULL DEFAULT '';

COMMENT ON COLUMN ember_schema.finance_partner_account.iban IS 'The IBAN of the shared account as the keeping station last listed it, for payment codes of dues collected on it; NULL without one.';
COMMENT ON COLUMN ember_schema.finance_partner_account.bic IS 'The BIC of the shared account as the keeping station last listed it, NULL without one.';
COMMENT ON COLUMN ember_schema.finance_partner_account.holder_name IS 'The name of the holder the money on the shared account or fund belongs to, as the keeping station last listed it, shown as the payee of a payment code.';

ALTER TABLE ember_schema.finance_dues_plan
    ADD COLUMN partner_account_id   INTEGER REFERENCES ember_schema.finance_partner_account (id) ON DELETE SET NULL,
    ADD COLUMN partner_category_id  INTEGER,
    ADD COLUMN partner_sync_pending BOOLEAN NOT NULL DEFAULT FALSE,
    ADD CONSTRAINT finance_dues_plan_target CHECK (
        (account_id IS NOT NULL AND category_id IS NOT NULL AND partner_account_id IS NULL)
        OR (account_id IS NULL AND category_id IS NULL));

CREATE INDEX idx_finance_dues_plan_partner_account ON ember_schema.finance_dues_plan (partner_account_id) WHERE partner_account_id IS NOT NULL;
CREATE INDEX idx_finance_dues_plan_partner_sync ON ember_schema.finance_dues_plan (id) WHERE partner_sync_pending;

COMMENT ON COLUMN ember_schema.finance_dues_plan.partner_account_id IS
    'References the account or fund of a partner station the dues are collected on, instead of an own account. NULL for a plan paid into an own account, and for a plan whose partnership ended, which then takes no payments.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.partner_category_id IS 'The category at the partner station its payments are booked on, for a plan collected on a partner''s account; NULL otherwise.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.partner_sync_pending IS 'Whether the open dues of a plan collected on a partner''s account still have to reach the partner station, which expects their payments by reference.';

-- A standing fee, such as the membership fee, is set up once and opens one period a year, each period a dues plan of its own.

CREATE TABLE ember_schema.finance_dues_fee
(
    id                     SERIAL PRIMARY KEY,
    station_id             INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    account_id             INTEGER REFERENCES ember_schema.finance_account (id),
    fund_id                INTEGER REFERENCES ember_schema.finance_fund (id) ON DELETE RESTRICT,
    category_id            INTEGER REFERENCES ember_schema.finance_category (id),
    partner_account_id     INTEGER REFERENCES ember_schema.finance_partner_account (id) ON DELETE SET NULL,
    partner_category_id    INTEGER,
    name                   TEXT        NOT NULL,
    amount_cents           BIGINT      NOT NULL CHECK (amount_cents BETWEEN 1 AND 99999999999),
    request_month          SMALLINT    NOT NULL CHECK (request_month BETWEEN 1 AND 12),
    request_day            SMALLINT    NOT NULL,
    due_month              SMALLINT    NOT NULL CHECK (due_month BETWEEN 1 AND 12),
    due_day                SMALLINT    NOT NULL,
    first_year             INTEGER     NOT NULL CHECK (first_year BETWEEN 1900 AND 2200),
    payer_restriction_mode TEXT        NOT NULL DEFAULT 'AND' CHECK (payer_restriction_mode IN ('AND', 'OR')),
    join_rule              TEXT        NOT NULL DEFAULT 'DUE_DATE_CUTS_OFF'
        CHECK (join_rule IN ('DUE_DATE_CUTS_OFF', 'JOINING_YEAR')),
    members_raise          BOOLEAN     NOT NULL DEFAULT FALSE,
    active                 BOOLEAN     NOT NULL DEFAULT TRUE,
    reactivated_on         DATE,
    created_by             INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT finance_dues_fee_request_day CHECK (request_day BETWEEN 1 AND CASE
        WHEN request_month = 2 THEN 28 WHEN request_month IN (4, 6, 9, 11) THEN 30 ELSE 31 END),
    CONSTRAINT finance_dues_fee_due_day CHECK (due_day BETWEEN 1 AND CASE
        WHEN due_month = 2 THEN 28 WHEN due_month IN (4, 6, 9, 11) THEN 30 ELSE 31 END),
    CONSTRAINT finance_dues_fee_due_after_request CHECK ((due_month, due_day) >= (request_month, request_day)),
    CONSTRAINT finance_dues_fee_fund_of_account CHECK ((account_id IS NULL) = (fund_id IS NULL)),
    CONSTRAINT finance_dues_fee_target CHECK (
        (account_id IS NOT NULL AND category_id IS NOT NULL AND partner_account_id IS NULL)
        OR (account_id IS NULL AND category_id IS NULL))
);

CREATE INDEX idx_finance_dues_fee_station ON ember_schema.finance_dues_fee (station_id);
CREATE INDEX idx_finance_dues_fee_account ON ember_schema.finance_dues_fee (account_id) WHERE account_id IS NOT NULL;
CREATE INDEX idx_finance_dues_fee_fund ON ember_schema.finance_dues_fee (fund_id) WHERE fund_id IS NOT NULL;
CREATE INDEX idx_finance_dues_fee_category ON ember_schema.finance_dues_fee (category_id) WHERE category_id IS NOT NULL;
CREATE INDEX idx_finance_dues_fee_partner_account ON ember_schema.finance_dues_fee (partner_account_id) WHERE partner_account_id IS NOT NULL;

COMMENT ON TABLE ember_schema.finance_dues_fee IS
    'A fee the members owe every year, such as the membership fee. Each year on its request date it opens that year''s period, a dues plan with one entry per member who pays then; amount, rates and due date are copied into the period, so a change of the fee reaches the next period only.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.station_id IS 'References the station that collects the fee.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.account_id IS 'References the own account the fee is paid into, NULL where it is collected on a partner''s account. An account with a fee is archived rather than removed; the key is checked at the end of the statement, so a station leaving takes both together.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.fund_id IS 'References the fund of that account the payments are booked on. NULL exactly for a fee collected on a partner''s account.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.category_id IS 'References the category of income the payments are booked on, NULL for a fee collected on a partner''s account. A category with a fee cannot be removed.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.partner_account_id IS 'References the account or fund of a partner station the fee is collected on, instead of an own account. NULL for a fee paid into an own account, and for one whose partnership ended, which then opens no period.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.partner_category_id IS 'The category at the partner station the payments are booked on, for a fee collected on a partner''s account; NULL otherwise.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.name IS 'What the fee is called, such as the membership fee; its periods carry it with the year.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.amount_cents IS 'The full amount a member owes in euro cents where none of the rates matches their groups or tags.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.request_month IS 'The month of the day each year the period opens and the members are asked to pay.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.request_day IS 'The day of the month the period opens. Only days every year has are taken, so the 29th of February is refused.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.due_month IS 'The month of the day each year the fee is due, never before the request date.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.due_day IS 'The day of the month the fee is due. Only days every year has are taken, so the 29th of February is refused.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.first_year IS 'The first year the fee opens a period for; no period opens for an earlier year. It changes only while the fee has opened no period.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.payer_restriction_mode IS 'How the payer restrictions combine: AND or OR.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.join_rule IS 'Whether a member joining after the due date pays from the next year (DUE_DATE_CUTS_OFF) or already in the year of joining (JOINING_YEAR).';
COMMENT ON COLUMN ember_schema.finance_dues_fee.members_raise IS 'Whether a member may set the amount of their own open dues higher, never below what the period asks of them.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.active IS 'Whether the fee still opens periods. An archived fee opens none; the periods it opened stay.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.reactivated_on IS 'The day at the station the fee was last taken back into use after being archived, NULL for a fee never taken back. A missed period of the year before is opened late only where its request date lies on or after this day, so the years the fee was archived stay without a period.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.created_by IS 'References the member who set the fee up, NULL when unknown.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.created_at IS 'When the fee was set up.';
COMMENT ON COLUMN ember_schema.finance_dues_fee.updated_at IS 'When the fee was last changed.';

CREATE TABLE ember_schema.finance_dues_fee_payer_restriction
(
    id        SERIAL PRIMARY KEY,
    fee_id    INT NOT NULL REFERENCES ember_schema.finance_dues_fee (id) ON DELETE CASCADE,
    user_type TEXT,
    group_id  INT REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id    INT REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    member_id INT REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    CHECK (num_nonnulls(user_type, group_id, tag_id, member_id) = 1)
);

CREATE INDEX idx_finance_dues_fee_payer_restriction_fee ON ember_schema.finance_dues_fee_payer_restriction (fee_id);

COMMENT ON TABLE ember_schema.finance_dues_fee_payer_restriction IS
    'Who pays a standing fee. Empty means every member of the station.';
COMMENT ON COLUMN ember_schema.finance_dues_fee_payer_restriction.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_dues_fee_payer_restriction.fee_id IS 'The fee the payers owe.';
COMMENT ON COLUMN ember_schema.finance_dues_fee_payer_restriction.user_type IS
    'Required user type. Exactly one of user_type/group_id/tag_id/member_id must be set.';
COMMENT ON COLUMN ember_schema.finance_dues_fee_payer_restriction.group_id IS 'Required group membership.';
COMMENT ON COLUMN ember_schema.finance_dues_fee_payer_restriction.tag_id IS 'Required tag.';
COMMENT ON COLUMN ember_schema.finance_dues_fee_payer_restriction.member_id IS
    'Specific member (always OR-connected, bypasses AND/OR mode).';

CREATE TABLE ember_schema.finance_dues_fee_rate
(
    fee_id       INTEGER NOT NULL REFERENCES ember_schema.finance_dues_fee (id) ON DELETE CASCADE,
    group_id     INTEGER REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    tag_id       INTEGER REFERENCES ember_schema.user_tag (id) ON DELETE CASCADE,
    amount_cents BIGINT  NOT NULL CHECK (amount_cents BETWEEN 1 AND 99999999999),
    CHECK (num_nonnulls(group_id, tag_id) = 1),
    UNIQUE (fee_id, group_id),
    UNIQUE (fee_id, tag_id)
);

CREATE INDEX idx_finance_dues_fee_rate_group ON ember_schema.finance_dues_fee_rate (group_id) WHERE group_id IS NOT NULL;
CREATE INDEX idx_finance_dues_fee_rate_tag ON ember_schema.finance_dues_fee_rate (tag_id) WHERE tag_id IS NOT NULL;

COMMENT ON TABLE ember_schema.finance_dues_fee_rate IS
    'A different amount a standing fee sets for the members of a group or the carriers of a tag, copied into each period it opens. A member matching several rates owes the lowest of them, one matching none the fee''s full amount.';
COMMENT ON COLUMN ember_schema.finance_dues_fee_rate.fee_id IS 'References the fee the rate belongs to.';
COMMENT ON COLUMN ember_schema.finance_dues_fee_rate.group_id IS 'References the group whose members owe the rate. Exactly one of group_id and tag_id is set.';
COMMENT ON COLUMN ember_schema.finance_dues_fee_rate.tag_id IS 'References the tag whose carriers owe the rate. Exactly one of group_id and tag_id is set.';
COMMENT ON COLUMN ember_schema.finance_dues_fee_rate.amount_cents IS 'What the members of the group or the carriers of the tag owe in euro cents.';

ALTER TABLE ember_schema.finance_dues_plan
    ADD COLUMN fee_id INTEGER REFERENCES ember_schema.finance_dues_fee (id),
    ADD CONSTRAINT finance_dues_plan_one_period_a_year UNIQUE (fee_id, year);

COMMENT ON COLUMN ember_schema.finance_dues_plan.fee_id IS
    'References the standing fee the plan is the period of, for its year; NULL for a plan of its own. A fee opens at most one period a year. A fee with periods is archived rather than removed; the key is checked at the end of the statement, so a station leaving takes both together.';


-- An open or settled claim: what somebody owes the station or the station owes somebody, paid by bookings. Dues entries, invoices and the copies of dues a partner station collects on an account here each own one claim; the claim holds the amount, the party, the reference and whether it was let go, its owner holds what is its own alone.

CREATE TABLE ember_schema.finance_claim
(
    id                  SERIAL PRIMARY KEY,
    station_id          INTEGER     NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    dues_entry_id       INTEGER UNIQUE REFERENCES ember_schema.finance_dues_entry (id) ON DELETE CASCADE,
    invoice_id          INTEGER UNIQUE REFERENCES ember_schema.finance_invoice (id) ON DELETE CASCADE,
    origin_partner_id   INTEGER REFERENCES ember_schema.federation_partner (id) ON DELETE CASCADE,
    origin_ref          INTEGER,
    origin_group        INTEGER,
    direction           TEXT        NOT NULL CHECK (direction IN ('RECEIVABLE', 'PAYABLE')),
    account_id          INTEGER REFERENCES ember_schema.finance_account (id),
    fund_id             INTEGER REFERENCES ember_schema.finance_fund (id) ON DELETE RESTRICT,
    category_id         INTEGER REFERENCES ember_schema.finance_category (id) ON DELETE RESTRICT,
    partner_account_id  INTEGER REFERENCES ember_schema.finance_partner_account (id) ON DELETE SET NULL,
    partner_category_id INTEGER,
    amount_cents        BIGINT CHECK (amount_cents IS NULL OR amount_cents BETWEEN 1 AND 99999999999),
    member_id           INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    counterparty_id     INTEGER REFERENCES ember_schema.finance_counterparty (id) ON DELETE SET NULL,
    party_name          TEXT        NOT NULL DEFAULT '',
    label               TEXT        NOT NULL DEFAULT '',
    reference           TEXT,
    purpose             TEXT        NOT NULL DEFAULT '',
    due_on              DATE,
    due_notice_sent_on  DATE,
    draft               BOOLEAN     NOT NULL DEFAULT FALSE,
    release_kind        TEXT CHECK (release_kind IN ('WAIVED', 'UNREGISTERED', 'LEFT', 'CANCELLED', 'PARTNER_ENDED')),
    release_note        TEXT        NOT NULL DEFAULT '',
    created_by          INTEGER REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (num_nonnulls(dues_entry_id, invoice_id, origin_partner_id) = 1),
    CHECK ((origin_partner_id IS NULL) = (origin_ref IS NULL)),
    CHECK ((origin_partner_id IS NULL) = (origin_group IS NULL)),
    CHECK (counterparty_id IS NULL OR member_id IS NULL),
    CHECK (draft OR amount_cents IS NOT NULL),
    CHECK (account_id IS NULL OR fund_id IS NOT NULL),
    CHECK ((dues_entry_id IS NULL AND origin_partner_id IS NULL) OR direction = 'RECEIVABLE'),
    UNIQUE (account_id, reference),
    UNIQUE (origin_partner_id, origin_ref)
);

CREATE INDEX idx_finance_claim_station ON ember_schema.finance_claim (station_id);
CREATE INDEX idx_finance_claim_account ON ember_schema.finance_claim (account_id, fund_id) WHERE account_id IS NOT NULL;
CREATE INDEX idx_finance_claim_reference ON ember_schema.finance_claim (reference) WHERE reference IS NOT NULL;
CREATE INDEX idx_finance_claim_member ON ember_schema.finance_claim (member_id) WHERE member_id IS NOT NULL;
CREATE INDEX idx_finance_claim_counterparty ON ember_schema.finance_claim (counterparty_id) WHERE counterparty_id IS NOT NULL;
CREATE INDEX idx_finance_claim_category ON ember_schema.finance_claim (category_id) WHERE category_id IS NOT NULL;
CREATE INDEX idx_finance_claim_invoice_due ON ember_schema.finance_claim (due_on) WHERE invoice_id IS NOT NULL AND NOT draft AND release_kind IS NULL;

COMMENT ON TABLE ember_schema.finance_claim IS
    'What somebody owes the station or the station owes somebody, open until its payments reach its amount, settled then, or let go. Exactly one owner holds it: a dues entry, an invoice, or a partner station whose dues it copies. Whether it is open or settled is never stored; it follows from its payments.';
COMMENT ON COLUMN ember_schema.finance_claim.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_claim.station_id IS 'References the station that holds the claim.';
COMMENT ON COLUMN ember_schema.finance_claim.dues_entry_id IS 'References the dues entry that owns the claim, or NULL for another owner.';
COMMENT ON COLUMN ember_schema.finance_claim.invoice_id IS 'References the invoice that owns the claim, or NULL for another owner.';
COMMENT ON COLUMN ember_schema.finance_claim.origin_partner_id IS 'References the partner station whose dues the claim copies, or NULL for another owner. Ending the partnership takes the copies; their bookings stay as plain income.';
COMMENT ON COLUMN ember_schema.finance_claim.origin_ref IS 'The dues entry at the partner station the copy stands for, set exactly with origin_partner_id.';
COMMENT ON COLUMN ember_schema.finance_claim.origin_group IS 'The dues plan at the partner station the copy belongs to, set exactly with origin_partner_id. A plan the partner sends again replaces its copies.';
COMMENT ON COLUMN ember_schema.finance_claim.direction IS 'RECEIVABLE for money coming in, PAYABLE for money going out; a payment carries the matching sign.';
COMMENT ON COLUMN ember_schema.finance_claim.account_id IS 'References the account the claim is paid on, NULL while it is a draft or where it is paid on a partner station''s account.';
COMMENT ON COLUMN ember_schema.finance_claim.fund_id IS 'References the fund of that account its payments are booked on, set exactly with account_id.';
COMMENT ON COLUMN ember_schema.finance_claim.category_id IS 'References the category its payments are booked on, or NULL where it is paid on a partner station''s account.';
COMMENT ON COLUMN ember_schema.finance_claim.partner_account_id IS 'References the account of a partner station the claim is paid on, as this station knows it; NULL for a claim on an own account, or once the partnership ended.';
COMMENT ON COLUMN ember_schema.finance_claim.partner_category_id IS 'The category at the partner station its payments are booked on, set with partner_account_id.';
COMMENT ON COLUMN ember_schema.finance_claim.amount_cents IS 'What is owed in full, in euro cents; NULL only while a draft.';
COMMENT ON COLUMN ember_schema.finance_claim.member_id IS 'References the member who owes or is owed, or NULL.';
COMMENT ON COLUMN ember_schema.finance_claim.counterparty_id IS 'References the address book entry that owes or is owed, or NULL.';
COMMENT ON COLUMN ember_schema.finance_claim.party_name IS 'The name of whoever owes or is owed as it was when the claim was made, so the claim stays readable when the member or entry is gone; only the reference for a partner''s copy.';
COMMENT ON COLUMN ember_schema.finance_claim.label IS 'What the claim is for as lists show it, such as the name of a dues plan.';
COMMENT ON COLUMN ember_schema.finance_claim.reference IS 'The payment reference a bank statement line names it by, or NULL; unique on its account and drawn unique across the instance.';
COMMENT ON COLUMN ember_schema.finance_claim.purpose IS 'The purpose a payment of the claim carries by default.';
COMMENT ON COLUMN ember_schema.finance_claim.due_on IS 'The day it is due, or NULL.';
COMMENT ON COLUMN ember_schema.finance_claim.due_notice_sent_on IS 'The due day the bookkeepers were last notified of for an invoice coming or being due, or NULL; a notice goes out again once due_on differs from it.';
COMMENT ON COLUMN ember_schema.finance_claim.draft IS 'Whether it is still a draft without amount or account, such as an invoice in the inbox.';
COMMENT ON COLUMN ember_schema.finance_claim.release_kind IS 'Why it was let go: WAIVED by hand, UNREGISTERED from the appointment it follows, LEFT the payers of a standing fee, CANCELLED as an invoice, PARTNER_ENDED with the partnership; NULL while it is owed.';
COMMENT ON COLUMN ember_schema.finance_claim.release_note IS 'The reason shown to the member and the bookkeepers, empty when none was given.';
COMMENT ON COLUMN ember_schema.finance_claim.created_by IS 'References the member who made the claim, NULL when the system made it or the member is gone.';
COMMENT ON COLUMN ember_schema.finance_claim.created_at IS 'When the claim was made.';
COMMENT ON COLUMN ember_schema.finance_claim.updated_at IS 'When the claim was last changed.';

CREATE TABLE ember_schema.finance_claim_payment
(
    booking_id INTEGER PRIMARY KEY REFERENCES ember_schema.finance_booking (id) ON DELETE CASCADE,
    claim_id   INTEGER NOT NULL REFERENCES ember_schema.finance_claim (id) ON DELETE CASCADE
);

CREATE INDEX idx_finance_claim_payment_claim ON ember_schema.finance_claim_payment (claim_id);

COMMENT ON TABLE ember_schema.finance_claim_payment IS
    'A booking that pays a claim. Several bookings may pay one claim; they add up. The booking is changed and removed through the claim only.';
COMMENT ON COLUMN ember_schema.finance_claim_payment.booking_id IS 'References the booking that paid.';
COMMENT ON COLUMN ember_schema.finance_claim_payment.claim_id IS 'References the claim it paid. An owner whose claim has payments is not removed, except when a partnership ends, a station leaves or an invoice is deleted after its retention ends; then the link goes and the booking stays as plain income.';

CREATE TABLE ember_schema.finance_claim_reported_payment
(
    claim_id          INTEGER     NOT NULL REFERENCES ember_schema.finance_claim (id) ON DELETE CASCADE,
    remote_booking_id INTEGER     NOT NULL,
    amount_cents      BIGINT      NOT NULL CHECK (amount_cents BETWEEN 1 AND 99999999999),
    paid_on           DATE        NOT NULL,
    reported_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (claim_id, remote_booking_id)
);

COMMENT ON TABLE ember_schema.finance_claim_reported_payment IS
    'A payment of a claim collected on a partner station''s account, as the partner station reported it. It counts like a booking paying the claim; an undo the partner reports removes it.';
COMMENT ON COLUMN ember_schema.finance_claim_reported_payment.claim_id IS 'References the claim it paid.';
COMMENT ON COLUMN ember_schema.finance_claim_reported_payment.remote_booking_id IS 'The booking at the partner station that took the money.';
COMMENT ON COLUMN ember_schema.finance_claim_reported_payment.amount_cents IS 'What was paid, in euro cents.';
COMMENT ON COLUMN ember_schema.finance_claim_reported_payment.paid_on IS 'The day the money arrived, as booked at the partner station.';
COMMENT ON COLUMN ember_schema.finance_claim_reported_payment.reported_at IS 'When the partner station reported it.';

CREATE TABLE ember_schema.finance_claim_report
(
    id           SERIAL PRIMARY KEY,
    claim_id     INTEGER REFERENCES ember_schema.finance_claim (id) ON DELETE SET NULL,
    partner_id   INTEGER     NOT NULL REFERENCES ember_schema.federation_partner (id) ON DELETE CASCADE,
    origin_ref   INTEGER     NOT NULL,
    booking_id   INTEGER     NOT NULL,
    amount_cents BIGINT      NOT NULL CHECK (amount_cents BETWEEN 1 AND 99999999999),
    paid_on      DATE        NOT NULL,
    undone       BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_finance_claim_report_claim ON ember_schema.finance_claim_report (claim_id);

COMMENT ON TABLE ember_schema.finance_claim_report IS
    'A payment or the undo of a payment of a partner station''s copied dues, waiting until the partner station has been told. Written in the transaction of the payment or undo, sent by a sweep and removed once delivered.';
COMMENT ON COLUMN ember_schema.finance_claim_report.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_claim_report.claim_id IS 'References the copy that was paid, NULL once the partner station no longer sends it; the report still goes out.';
COMMENT ON COLUMN ember_schema.finance_claim_report.partner_id IS 'References the partner station to tell.';
COMMENT ON COLUMN ember_schema.finance_claim_report.origin_ref IS 'The dues entry at the partner station the payment was made for.';
COMMENT ON COLUMN ember_schema.finance_claim_report.booking_id IS 'The booking that took the money, kept as a number since an undo removes the booking.';
COMMENT ON COLUMN ember_schema.finance_claim_report.amount_cents IS 'What was paid, in euro cents.';
COMMENT ON COLUMN ember_schema.finance_claim_report.paid_on IS 'The day the money arrived.';
COMMENT ON COLUMN ember_schema.finance_claim_report.undone IS 'Whether the payment was taken back rather than made.';
COMMENT ON COLUMN ember_schema.finance_claim_report.created_at IS 'When the payment or the undo happened.';

-- An invoice issued for dues bills the claim of the dues instead of owning one, so dues and their invoice share one amount and one state.
ALTER TABLE ember_schema.finance_invoice
    ADD COLUMN bills_claim_id INTEGER REFERENCES ember_schema.finance_claim (id) ON DELETE SET NULL;

CREATE UNIQUE INDEX idx_finance_invoice_bills_claim
    ON ember_schema.finance_invoice (bills_claim_id) WHERE bills_claim_id IS NOT NULL AND NOT cancelled;

COMMENT ON COLUMN ember_schema.finance_invoice.bills_claim_id IS
    'References the claim of the dues an issued invoice bills, NULL for an invoice owning its own claim. Of the invoices billing one claim at most one is not cancelled.';

-- A reimbursement assigned to an account a partner station shares is forwarded there, and the partner reports back how it moves on.
ALTER TABLE ember_schema.finance_reimbursement
    ADD COLUMN partner_account_id INTEGER REFERENCES ember_schema.finance_partner_account (id) ON DELETE SET NULL,
    ADD COLUMN partner_id         INTEGER REFERENCES ember_schema.federation_partner (id) ON DELETE SET NULL,
    ADD COLUMN remote_state       TEXT CHECK (remote_state IN ('ASSIGNED', 'APPROVED', 'PAID')),
    ADD COLUMN origin_partner_id  INTEGER REFERENCES ember_schema.federation_partner (id) ON DELETE SET NULL,
    ADD COLUMN origin_ref         INTEGER,
    ADD COLUMN payee_iban         TEXT,
    ADD COLUMN payee_bic          TEXT,
    ADD CONSTRAINT finance_reimbursement_one_place CHECK (account_id IS NULL OR partner_account_id IS NULL);

CREATE UNIQUE INDEX idx_finance_reimbursement_origin
    ON ember_schema.finance_reimbursement (origin_partner_id, origin_ref) WHERE outcome IS NULL;

COMMENT ON COLUMN ember_schema.finance_reimbursement.partner_account_id IS 'References the account of a partner station the reimbursement was forwarded to, NULL while it is not forwarded or once the partner station no longer shares the account.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.partner_id IS 'References the partner station the reimbursement was forwarded to, NULL while it is not forwarded or once the partnership ended.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.remote_state IS 'How far the partner station a reimbursement was forwarded to has taken it, as it last reported: ASSIGNED, APPROVED or PAID. NULL while it is not forwarded.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.origin_partner_id IS 'References the partner station that forwarded the reimbursement here, NULL for one filed here or once the partnership ended.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.origin_ref IS 'The reimbursement at the partner station that forwarded it here, NULL for one filed here. Kept after the partnership ended, which marks a forwarded reimbursement. Of the reimbursements a partner station forwarded under one reference, at most one runs, so one given back can be forwarded again.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.payee_iban IS 'The IBAN of the member of the partner station a forwarded reimbursement is paid to, as that station sent it. Read only for its payment; removed once it is paid in full and when it ends otherwise.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.payee_bic IS 'The BIC of the member a forwarded reimbursement is paid to, or NULL. Removed with the IBAN.';

CREATE TABLE ember_schema.finance_reimbursement_report
(
    id         SERIAL PRIMARY KEY,
    partner_id INTEGER     NOT NULL REFERENCES ember_schema.federation_partner (id) ON DELETE CASCADE,
    ref        INTEGER     NOT NULL,
    state      TEXT        NOT NULL CHECK (state IN ('APPROVED', 'PAID', 'UNPAID', 'REJECTED', 'RETURNED', 'RECALLED')),
    reason     TEXT        NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_finance_reimbursement_report_partner ON ember_schema.finance_reimbursement_report (partner_id);

COMMENT ON TABLE ember_schema.finance_reimbursement_report IS
    'A step of a forwarded reimbursement waiting until the other station has been told: approved, paid, rejected or returned as reported by the station it was forwarded to, or recalled by the station it came from when its member is deleted. Written in the transaction of the step, sent by a sweep and removed once delivered.';
COMMENT ON COLUMN ember_schema.finance_reimbursement_report.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_reimbursement_report.partner_id IS 'References the partner station to tell.';
COMMENT ON COLUMN ember_schema.finance_reimbursement_report.ref IS 'The reimbursement at the station it was filed with, which both stations name it by.';
COMMENT ON COLUMN ember_schema.finance_reimbursement_report.state IS 'The step: APPROVED, PAID, UNPAID, REJECTED or RETURNED to the station it came from, RECALLED to the station it was forwarded to.';
COMMENT ON COLUMN ember_schema.finance_reimbursement_report.reason IS 'Why it was rejected, for its member; empty otherwise.';
COMMENT ON COLUMN ember_schema.finance_reimbursement_report.created_at IS 'When the step happened.';

INSERT INTO ember_schema.station_permission (name)
VALUES ('FINANCE_MANAGER'), ('FINANCE_REIMBURSE'), ('FINANCE_BUDGET_READ')
ON CONFLICT (name) DO NOTHING;

-- A member marked former while a reimbursement of theirs still runs keeps a mail address on it, for the plain mails about it.

ALTER TABLE ember_schema.finance_reimbursement
    ADD COLUMN former_mail TEXT;

COMMENT ON COLUMN ember_schema.finance_reimbursement.former_mail IS 'The mail address of the member''s account, copied when the member was marked former while the reimbursement still ran, so its approval, payout or rejection reaches them as a plain mail without signing in; NULL otherwise, and removed once the reimbursement is done.';

-- A partner station is billed for the sign-ups of its members to an appointment with one collective invoice.

CREATE TABLE ember_schema.finance_partner_signup_billing
(
    id               SERIAL PRIMARY KEY,
    invoice_id       INTEGER NOT NULL REFERENCES ember_schema.finance_invoice (id) ON DELETE CASCADE,
    plan_id          INTEGER REFERENCES ember_schema.finance_dues_plan (id) ON DELETE SET NULL,
    registration_id  INTEGER REFERENCES ember_schema.event_federation_registration (id) ON DELETE SET NULL,
    partner_id       INTEGER REFERENCES ember_schema.federation_partner (id) ON DELETE SET NULL,
    remote_member_id TEXT    NOT NULL,
    name             TEXT    NOT NULL
);

CREATE INDEX idx_finance_partner_signup_billing_invoice ON ember_schema.finance_partner_signup_billing (invoice_id);
CREATE INDEX idx_finance_partner_signup_billing_plan ON ember_schema.finance_partner_signup_billing (plan_id);
CREATE INDEX idx_finance_partner_signup_billing_registration ON ember_schema.finance_partner_signup_billing (registration_id);

COMMENT ON TABLE ember_schema.finance_partner_signup_billing IS
    'A position of a collective invoice: one sign-up of a partner station''s member to an appointment date with a fee, billed to the partner station. A sign-up on an invoice that is not cancelled is not billed again. Kept with its invoice, so the positions stay readable once the partnership ends.';
COMMENT ON COLUMN ember_schema.finance_partner_signup_billing.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.finance_partner_signup_billing.invoice_id IS 'References the collective invoice the sign-up is a position of; the row goes with the invoice.';
COMMENT ON COLUMN ember_schema.finance_partner_signup_billing.plan_id IS 'References the fee of the appointment date the sign-up was billed for, NULL once the fee is removed.';
COMMENT ON COLUMN ember_schema.finance_partner_signup_billing.registration_id IS 'References the partner member''s sign-up, NULL once it is gone with the partnership. A sign-up no longer accepted after billing stays linked, for the bookkeeper to settle by hand.';
COMMENT ON COLUMN ember_schema.finance_partner_signup_billing.partner_id IS 'References the partner station billed, NULL once the partnership ended.';
COMMENT ON COLUMN ember_schema.finance_partner_signup_billing.remote_member_id IS 'The member at the partner station the sign-up was for, as that station names them.';
COMMENT ON COLUMN ember_schema.finance_partner_signup_billing.name IS 'The participant''s name as the invoice lists it: the name the partner station last sent, or a placeholder naming the partner station. Kept under the bookkeeping duty with its invoice.';

-- Finance starts switched off: no organisation gets finance pages it did not ask for.

INSERT INTO ember_schema.station_disabled_module (station_id, module)
SELECT id, 'FINANCE'
FROM ember_schema.station
ON CONFLICT DO NOTHING;

-- An appointment and an event group can name the budget they spend, and a reimbursement the appointment its money was laid out for.

ALTER TABLE ember_schema.station_event
    ADD COLUMN finance_budget_id INTEGER REFERENCES ember_schema.finance_budget (id) ON DELETE SET NULL;

ALTER TABLE ember_schema.event_group
    ADD COLUMN finance_budget_id INTEGER REFERENCES ember_schema.finance_budget (id) ON DELETE SET NULL;

ALTER TABLE ember_schema.finance_reimbursement
    ADD COLUMN event_id INTEGER REFERENCES ember_schema.station_event (id) ON DELETE SET NULL;

CREATE INDEX idx_station_event_finance_budget ON ember_schema.station_event (finance_budget_id) WHERE finance_budget_id IS NOT NULL;
CREATE INDEX idx_event_group_finance_budget ON ember_schema.event_group (finance_budget_id) WHERE finance_budget_id IS NOT NULL;
CREATE INDEX idx_finance_reimbursement_event ON ember_schema.finance_reimbursement (event_id) WHERE event_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.station_event.finance_budget_id IS
    'References the budget of the appointment''s financial year it spends, chosen by whoever edits appointments; NULL for none, and once the budget is removed. A part of an event group without one of its own spends the group''s.';
COMMENT ON COLUMN ember_schema.event_group.finance_budget_id IS
    'References the budget of the financial year of the group''s first part that the event group spends, chosen by whoever edits appointments; NULL for none, and once the budget is removed.';
COMMENT ON COLUMN ember_schema.finance_reimbursement.event_id IS
    'References the appointment the money was laid out for, named by the member who filed it; NULL for none, and once the appointment is removed. Its budget is shown to whoever sorts the reimbursement.';

-- A procurement can be ordered against a budget, and gear a member bought can name the reimbursement that paid for it.

ALTER TABLE ember_schema.equipment_procurement
    ADD COLUMN finance_budget_id INTEGER REFERENCES ember_schema.finance_budget (id) ON DELETE SET NULL,
    ADD COLUMN reimbursement_id  INTEGER REFERENCES ember_schema.finance_reimbursement (id) ON DELETE SET NULL,
    ADD CONSTRAINT equipment_procurement_one_payment CHECK (invoice_id IS NULL OR reimbursement_id IS NULL);

CREATE INDEX idx_equipment_procurement_finance_budget ON ember_schema.equipment_procurement (finance_budget_id) WHERE finance_budget_id IS NOT NULL;
CREATE INDEX idx_equipment_procurement_reimbursement ON ember_schema.equipment_procurement (reimbursement_id) WHERE reimbursement_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.equipment_procurement.finance_budget_id IS
    'References the budget the procurement is ordered against, chosen by whoever manages procurements among the budgets they read; NULL for none, and once the budget is removed. While ordered and not paid, its price counts as ordered on the budget.';
COMMENT ON COLUMN ember_schema.equipment_procurement.reimbursement_id IS
    'References the paid reimbursement of the member who bought the gear, linked by its handler or a bookkeeper of its whole account; NULL for none, and once the reimbursement is removed. Its amount is shared out as the prices of the procurements naming it. Never set together with an invoice.';

-- A federation group: stations join it instead of federating one by one, and joining federates a station with
-- every member. The group lives on its host instance; every member instance keeps the last roster it received.

ALTER TABLE ember_schema.federation_partner
    ADD COLUMN IF NOT EXISTS direct BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE ember_schema.federation_partner
SET direct = NOT cluster_managed;

COMMENT ON COLUMN ember_schema.federation_partner.direct IS
    'TRUE when the station made this pair itself, by invite or request. A pair that is neither direct nor cluster-managed exists only for the federation groups that hold it and goes with the last of them.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_group
(
    id                    SERIAL PRIMARY KEY,
    uid                   UUID        NOT NULL UNIQUE,
    name                  TEXT        NOT NULL,
    description           TEXT        NOT NULL DEFAULT '',
    logo_key              TEXT        NULL,
    host_station_uid      UUID        NOT NULL,
    host_remote_host      TEXT        NULL,
    host_public_key       TEXT        NOT NULL,
    roster_version        BIGINT      NOT NULL DEFAULT 1,
    join_policy           TEXT        NOT NULL DEFAULT 'REQUEST' CHECK (join_policy IN ('REQUEST', 'INVITE')),
    discovery_visibility  TEXT        NOT NULL DEFAULT 'NONE' CHECK (discovery_visibility IN ('NONE', 'INSTANCE', 'PUBLIC')),
    intended_capabilities TEXT[]      NOT NULL DEFAULT '{}',
    roster_fetched_at     TIMESTAMPTZ NULL,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);

COMMENT ON TABLE ember_schema.federation_group IS
    'Federation groups this instance hosts or has a member station in. The host keeps the authoritative copy; member instances keep the last roster they received.';
COMMENT ON COLUMN ember_schema.federation_group.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.federation_group.uid IS 'The group identifier, the same on every instance that knows the group.';
COMMENT ON COLUMN ember_schema.federation_group.name IS 'Name of the group, set by its managers.';
COMMENT ON COLUMN ember_schema.federation_group.description IS 'Description of the group, set by its managers. Empty when none.';
COMMENT ON COLUMN ember_schema.federation_group.logo_key IS 'Storage key of the group logo in the host station''s storage. NULL when the group has no logo.';
COMMENT ON COLUMN ember_schema.federation_group.host_station_uid IS 'The manager station whose instance hosts the group.';
COMMENT ON COLUMN ember_schema.federation_group.host_remote_host IS 'Where the host instance is reached. NULL when this instance hosts the group.';
COMMENT ON COLUMN ember_schema.federation_group.host_public_key IS 'The host station''s federation key. A roster is applied only when this key signed it.';
COMMENT ON COLUMN ember_schema.federation_group.roster_version IS 'Raised by the host on every change to members, managers, exclusions or settings; a member instance applies a roster only when it is newer than the one it holds.';
COMMENT ON COLUMN ember_schema.federation_group.join_policy IS 'REQUEST: stations with the group code or the discovery entry may ask to join. INVITE: only invite codes admit a station.';
COMMENT ON COLUMN ember_schema.federation_group.discovery_visibility IS 'Who sees the group in discovery, as for a station: NONE, INSTANCE (the host instance''s own discovery page) or PUBLIC (every peer).';
COMMENT ON COLUMN ember_schema.federation_group.intended_capabilities IS 'The features the managers meant the group for. New group pairs start with only these switched on.';
COMMENT ON COLUMN ember_schema.federation_group.roster_fetched_at IS 'When this instance last received the roster from the host. NULL on the host itself and before the first roster.';
COMMENT ON COLUMN ember_schema.federation_group.created_at IS 'When the group was created.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_group_member
(
    group_id             INT         NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    station_uid          UUID        NOT NULL,
    remote_host          TEXT        NULL,
    station_name         TEXT        NOT NULL,
    station_public_key   TEXT        NOT NULL,
    role                 TEXT        NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('MEMBER', 'MANAGER')),
    joined_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    membership_signature TEXT        NOT NULL,
    last_seen_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (group_id, station_uid)
);

CREATE INDEX IF NOT EXISTS idx_federation_group_member_station
    ON ember_schema.federation_group_member (station_uid);

COMMENT ON TABLE ember_schema.federation_group_member IS
    'The member stations of a federation group, as the host keeps them and every member instance mirrors them.';
COMMENT ON COLUMN ember_schema.federation_group_member.group_id IS 'The group.';
COMMENT ON COLUMN ember_schema.federation_group_member.station_uid IS 'The member station, as its own instance knows it.';
COMMENT ON COLUMN ember_schema.federation_group_member.remote_host IS 'Where the member station''s instance is reached. NULL when the station lives on this instance.';
COMMENT ON COLUMN ember_schema.federation_group_member.station_name IS 'Name of the member station as it last sent it, shown as text only.';
COMMENT ON COLUMN ember_schema.federation_group_member.station_public_key IS 'The member station''s federation key. Group pairs with the station are made with it.';
COMMENT ON COLUMN ember_schema.federation_group_member.role IS 'MANAGER stations accept and decline requests, remove members and change the group; MEMBER stations do not.';
COMMENT ON COLUMN ember_schema.federation_group_member.joined_at IS 'When the station joined the group.';
COMMENT ON COLUMN ember_schema.federation_group_member.membership_signature IS 'The member station''s own signature over the group uid, its uid and its key, so the host cannot swap its key without it showing.';
COMMENT ON COLUMN ember_schema.federation_group_member.last_seen_at IS 'On the host: when the member station''s instance last fetched the roster or called about the group. A member unseen for long is dropped.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_group_exclusion
(
    group_id             INT         NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    station_uid          UUID        NOT NULL,
    excluded_station_uid UUID        NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (group_id, station_uid, excluded_station_uid),
    CHECK (station_uid <> excluded_station_uid)
);

COMMENT ON TABLE ember_schema.federation_group_exclusion IS
    'Members of a federation group that a member station does not want to be paired with. Neither side gets a group pair across it, and shares to the group do not reach across it in either direction.';
COMMENT ON COLUMN ember_schema.federation_group_exclusion.group_id IS 'The group.';
COMMENT ON COLUMN ember_schema.federation_group_exclusion.station_uid IS 'The member station that marked the other one.';
COMMENT ON COLUMN ember_schema.federation_group_exclusion.excluded_station_uid IS 'The member station it does not want to be paired with.';
COMMENT ON COLUMN ember_schema.federation_group_exclusion.created_at IS 'When the mark was set.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_group_request
(
    id                   SERIAL PRIMARY KEY,
    group_id             INT         NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    station_uid          UUID        NOT NULL,
    remote_host          TEXT        NULL,
    station_name         TEXT        NOT NULL,
    station_public_key   TEXT        NOT NULL,
    remote_instance_key  TEXT        NULL,
    contract             JSONB       NULL,
    message              TEXT        NOT NULL DEFAULT '',
    membership_signature TEXT        NOT NULL,
    status               TEXT        NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED')),
    answered_by          UUID        NULL,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    answered_at          TIMESTAMPTZ NULL,
    UNIQUE (group_id, station_uid)
);

CREATE INDEX IF NOT EXISTS idx_federation_group_request_open
    ON ember_schema.federation_group_request (group_id, created_at) WHERE status = 'PENDING';

COMMENT ON TABLE ember_schema.federation_group_request IS
    'Requests to join a federation group this instance hosts, until they are answered and for the cooldown after a decline.';
COMMENT ON COLUMN ember_schema.federation_group_request.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.federation_group_request.group_id IS 'The group asked.';
COMMENT ON COLUMN ember_schema.federation_group_request.station_uid IS 'The station asking to join.';
COMMENT ON COLUMN ember_schema.federation_group_request.remote_host IS 'Where the asking station''s instance is reached. NULL when it lives on this instance.';
COMMENT ON COLUMN ember_schema.federation_group_request.station_name IS 'Name of the asking station as it was sent, shown as text only.';
COMMENT ON COLUMN ember_schema.federation_group_request.station_public_key IS 'The asking station''s federation key.';
COMMENT ON COLUMN ember_schema.federation_group_request.remote_instance_key IS 'The discovery key of the asking station''s instance, which signed the request. NULL for a station on this instance.';
COMMENT ON COLUMN ember_schema.federation_group_request.contract IS 'The federation contract the asking instance spoke. NULL for a station on this instance.';
COMMENT ON COLUMN ember_schema.federation_group_request.message IS 'What the asking station wrote to the managers. Empty when nothing.';
COMMENT ON COLUMN ember_schema.federation_group_request.membership_signature IS 'The asking station''s signature over the group uid, its uid and its key, kept for the membership once accepted.';
COMMENT ON COLUMN ember_schema.federation_group_request.status IS 'PENDING until a manager answers, then ACCEPTED or DECLINED.';
COMMENT ON COLUMN ember_schema.federation_group_request.answered_by IS 'The manager station that answered. NULL while pending.';
COMMENT ON COLUMN ember_schema.federation_group_request.created_at IS 'When the request was received. A request sent again after the cooldown starts here anew.';
COMMENT ON COLUMN ember_schema.federation_group_request.answered_at IS 'When a manager answered, or the request was declined for its age. NULL while pending.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_group_invite
(
    id         SERIAL PRIMARY KEY,
    group_id   INT         NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    token_hash TEXT        NOT NULL UNIQUE,
    created_by UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ NULL,
    used_by    UUID        NULL
);

CREATE INDEX IF NOT EXISTS idx_federation_group_invite_group
    ON ember_schema.federation_group_invite (group_id);

COMMENT ON TABLE ember_schema.federation_group_invite IS
    'Invite codes to a federation group this instance hosts. An invite carries the managers'' consent, so the station holding it joins at once.';
COMMENT ON COLUMN ember_schema.federation_group_invite.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.federation_group_invite.group_id IS 'The group the invite admits to.';
COMMENT ON COLUMN ember_schema.federation_group_invite.token_hash IS 'SHA-256 of the invite token. The token itself is shown once and never stored.';
COMMENT ON COLUMN ember_schema.federation_group_invite.created_by IS 'The manager station that issued the invite.';
COMMENT ON COLUMN ember_schema.federation_group_invite.created_at IS 'When the invite was issued.';
COMMENT ON COLUMN ember_schema.federation_group_invite.expires_at IS 'After this the invite admits nobody.';
COMMENT ON COLUMN ember_schema.federation_group_invite.used_at IS 'When a station joined with the invite. NULL while unused; an invite admits one station.';
COMMENT ON COLUMN ember_schema.federation_group_invite.used_by IS 'The station that joined with the invite. NULL while unused.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_group_ban
(
    group_id    INT         NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    station_uid UUID        NOT NULL,
    station_name TEXT       NOT NULL,
    banned_by   UUID        NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (group_id, station_uid)
);

COMMENT ON TABLE ember_schema.federation_group_ban IS
    'Stations removed from a federation group this instance hosts. A banned station can neither ask to join nor use an invite until a manager lifts the ban.';
COMMENT ON COLUMN ember_schema.federation_group_ban.group_id IS 'The group.';
COMMENT ON COLUMN ember_schema.federation_group_ban.station_uid IS 'The removed station.';
COMMENT ON COLUMN ember_schema.federation_group_ban.station_name IS 'Name of the removed station when it was removed, shown as text only.';
COMMENT ON COLUMN ember_schema.federation_group_ban.banned_by IS 'The manager station that removed it.';
COMMENT ON COLUMN ember_schema.federation_group_ban.created_at IS 'When it was removed.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_partner_group
(
    partner_id INT NOT NULL REFERENCES ember_schema.federation_partner (id) ON DELETE CASCADE,
    group_id   INT NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    PRIMARY KEY (partner_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_federation_partner_group_group
    ON ember_schema.federation_partner_group (group_id);

COMMENT ON TABLE ember_schema.federation_partner_group IS
    'The federation groups that hold a pair. A pair with at least one link here cannot be ended by its station; it goes when the last group lets go of it, unless the station made it itself or a cluster holds it.';
COMMENT ON COLUMN ember_schema.federation_partner_group.partner_id IS 'The pair, as the local station''s row.';
COMMENT ON COLUMN ember_schema.federation_partner_group.group_id IS 'A group that holds it.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_group_join
(
    id            SERIAL PRIMARY KEY,
    station_id    INT         NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    group_uid     UUID        NOT NULL,
    host_base_url TEXT        NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    checked_at    TIMESTAMPTZ NULL,
    UNIQUE (station_id, group_uid)
);

COMMENT ON TABLE ember_schema.federation_group_join IS
    'Requests to join a federation group hosted by another instance that a station here sent and that are not answered yet. The first roster of such a group is taken only while one is open, and only from the host it was sent to.';
COMMENT ON COLUMN ember_schema.federation_group_join.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.federation_group_join.station_id IS 'The station here that asked to join.';
COMMENT ON COLUMN ember_schema.federation_group_join.group_uid IS 'The group it asked to join.';
COMMENT ON COLUMN ember_schema.federation_group_join.host_base_url IS 'Where the instance hosting the group is reached, as the group code named it.';
COMMENT ON COLUMN ember_schema.federation_group_join.created_at IS 'When the station asked. A roster sealed before this is not taken for it.';
COMMENT ON COLUMN ember_schema.federation_group_join.checked_at IS 'When this instance last asked the host whether the station got in. NULL before the first time.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_group_handover
(
    group_uid         UUID        PRIMARY KEY,
    new_host_base_url TEXT        NOT NULL,
    roster_payload    TEXT        NOT NULL,
    roster_signature  TEXT        NOT NULL,
    state_payload     TEXT        NULL,
    pending           BOOLEAN     NOT NULL DEFAULT FALSE,
    handed_over_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

COMMENT ON TABLE ember_schema.federation_group_handover IS
    'The last host change of a federation group this instance hosts or hosted: the roster the old host sealed naming the new host. For a while it is handed to members fetching the roster here, so a member that missed it follows the group. While a handover to another instance waits for its answer, the group takes no changes.';
COMMENT ON COLUMN ember_schema.federation_group_handover.group_uid IS 'The group.';
COMMENT ON COLUMN ember_schema.federation_group_handover.new_host_base_url IS 'Where the instance hosting the group after the change is reached.';
COMMENT ON COLUMN ember_schema.federation_group_handover.roster_payload IS 'The last roster this instance sealed for the group, naming the new host, as it travels.';
COMMENT ON COLUMN ember_schema.federation_group_handover.roster_signature IS 'The signature of the old host station over that roster.';
COMMENT ON COLUMN ember_schema.federation_group_handover.state_payload IS 'Everything the old host kept of the group, as it travels to the new host, while the handover waits for its answer. NULL once it is done.';
COMMENT ON COLUMN ember_schema.federation_group_handover.pending IS 'TRUE while the new host has not confirmed the handover yet; the group takes no changes meanwhile.';
COMMENT ON COLUMN ember_schema.federation_group_handover.handed_over_at IS 'When the group was handed over. After 90 days the record is removed.';
CREATE TABLE IF NOT EXISTS ember_schema.discovery_group_cache
(
    instance_public_key TEXT        NOT NULL REFERENCES ember_schema.discovery_peer (public_key) ON DELETE CASCADE,
    group_uid           TEXT        NOT NULL,
    payload             JSONB       NOT NULL,
    fetched_at          TIMESTAMPTZ NOT NULL,
    logo_checked_at     TIMESTAMPTZ NULL,
    logo_stored         BOOLEAN     NOT NULL DEFAULT FALSE,
    logo_etag           TEXT        NULL,
    logo_last_modified  TEXT        NULL,
    PRIMARY KEY (instance_public_key, group_uid)
);

COMMENT ON TABLE ember_schema.discovery_group_cache IS
    'The federation groups other instances publish in discovery, cached per instance and group, so the discovery page lists them without asking every instance.';
COMMENT ON COLUMN ember_schema.discovery_group_cache.instance_public_key IS 'The discovery key of the instance hosting the group.';
COMMENT ON COLUMN ember_schema.discovery_group_cache.group_uid IS 'The group, as the identifier the instance published it under.';
COMMENT ON COLUMN ember_schema.discovery_group_cache.payload IS 'The group card as the instance publishes it in its discovery answer: name, description, logo address, member count, intended features, join policy and the name of the host station.';
COMMENT ON COLUMN ember_schema.discovery_group_cache.fetched_at IS 'When the card was last fetched.';
COMMENT ON COLUMN ember_schema.discovery_group_cache.logo_checked_at IS 'When this instance last asked the other instance for the group''s logo. NULL until it has asked once.';
COMMENT ON COLUMN ember_schema.discovery_group_cache.logo_stored IS 'Whether this instance keeps a copy of the group''s logo, which the discovery page shows in place of the other instance''s own.';
COMMENT ON COLUMN ember_schema.discovery_group_cache.logo_etag IS 'The entity tag the other instance sent with the logo copied here, asked back with so an unchanged logo is not sent again. NULL when none was sent.';
COMMENT ON COLUMN ember_schema.discovery_group_cache.logo_last_modified IS 'The modification date the other instance sent with the logo copied here, as it was sent. NULL when none was sent.';
-- Quiz catalogs and test protocols were shared with every partner whatever scope a share stored, and their target
-- tables were never read. From now on the scope and the targets count, so every share stored so far becomes a share
-- with every partner, as it was served, and the unread targets go.

UPDATE ember_schema.federation_quiz_share
SET share_scope = 'ALL_PARTNERS'
WHERE share_scope <> 'ALL_PARTNERS';

UPDATE ember_schema.federation_protocol_share
SET share_scope = 'ALL_PARTNERS'
WHERE share_scope <> 'ALL_PARTNERS';

DELETE FROM ember_schema.federation_quiz_share_target;

DELETE FROM ember_schema.federation_protocol_share_target;

-- Content can be shared with a federation group instead of with each member station. A share is aimed at groups
-- next to partners and reaches every station whose pair with the sharing station the group currently holds.

CREATE TABLE IF NOT EXISTS ember_schema.event_federation_share_target_group
(
    share_id INT NOT NULL REFERENCES ember_schema.event_federation_share (id) ON DELETE CASCADE,
    group_id INT NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    PRIMARY KEY (share_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_event_federation_share_target_group_group
    ON ember_schema.event_federation_share_target_group (group_id);

COMMENT ON TABLE ember_schema.event_federation_share_target_group IS
    'The federation groups an appointment is shared with, where its share is aimed at groups. A group reaches the member stations it currently holds a pair with.';
COMMENT ON COLUMN ember_schema.event_federation_share_target_group.share_id IS 'The appointment share.';
COMMENT ON COLUMN ember_schema.event_federation_share_target_group.group_id IS 'A federation group the station is a member of.';

CREATE TABLE IF NOT EXISTS ember_schema.event_template_federation_share_target_group
(
    share_id INT NOT NULL REFERENCES ember_schema.event_template_federation_share (id) ON DELETE CASCADE,
    group_id INT NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    PRIMARY KEY (share_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_event_template_federation_share_target_group_group
    ON ember_schema.event_template_federation_share_target_group (group_id);

COMMENT ON TABLE ember_schema.event_template_federation_share_target_group IS
    'The federation groups an appointment made from the template is shared with, where the template''s share is aimed at groups.';
COMMENT ON COLUMN ember_schema.event_template_federation_share_target_group.share_id IS 'The template share.';
COMMENT ON COLUMN ember_schema.event_template_federation_share_target_group.group_id IS 'A federation group the station is a member of.';

CREATE TABLE IF NOT EXISTS ember_schema.event_group_share_target_group
(
    event_group_id INT NOT NULL REFERENCES ember_schema.event_group_share (event_group_id) ON DELETE CASCADE,
    group_id INT NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    PRIMARY KEY (event_group_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_event_group_share_target_group_group
    ON ember_schema.event_group_share_target_group (group_id);

COMMENT ON TABLE ember_schema.event_group_share_target_group IS
    'The federation groups an event group is shared with, where its share is aimed at groups. Its parts carry the same groups.';
COMMENT ON COLUMN ember_schema.event_group_share_target_group.event_group_id IS 'The shared event group.';
COMMENT ON COLUMN ember_schema.event_group_share_target_group.group_id IS 'A federation group the station is a member of.';

CREATE TABLE IF NOT EXISTS ember_schema.news_federation_share_target_group
(
    share_id INT NOT NULL REFERENCES ember_schema.news_federation_share (id) ON DELETE CASCADE,
    group_id INT NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    PRIMARY KEY (share_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_news_federation_share_target_group_group
    ON ember_schema.news_federation_share_target_group (group_id);

COMMENT ON TABLE ember_schema.news_federation_share_target_group IS
    'The federation groups a news entry is shared with, where its share is aimed at groups.';
COMMENT ON COLUMN ember_schema.news_federation_share_target_group.share_id IS 'The news share.';
COMMENT ON COLUMN ember_schema.news_federation_share_target_group.group_id IS 'A federation group the station is a member of.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_kb_share_target_group
(
    share_id INT NOT NULL REFERENCES ember_schema.federation_kb_share (id) ON DELETE CASCADE,
    group_id INT NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    PRIMARY KEY (share_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_federation_kb_share_target_group_group
    ON ember_schema.federation_kb_share_target_group (group_id);

COMMENT ON TABLE ember_schema.federation_kb_share_target_group IS
    'The federation groups a knowledge folder or article is shared with, where its share is aimed at groups.';
COMMENT ON COLUMN ember_schema.federation_kb_share_target_group.share_id IS 'The knowledge share.';
COMMENT ON COLUMN ember_schema.federation_kb_share_target_group.group_id IS 'A federation group the station is a member of.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_quiz_share_target_group
(
    share_id INT NOT NULL REFERENCES ember_schema.federation_quiz_share (id) ON DELETE CASCADE,
    group_id INT NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    PRIMARY KEY (share_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_federation_quiz_share_target_group_group
    ON ember_schema.federation_quiz_share_target_group (group_id);

COMMENT ON TABLE ember_schema.federation_quiz_share_target_group IS
    'The federation groups a quiz catalog is shared with, where its share is aimed at groups.';
COMMENT ON COLUMN ember_schema.federation_quiz_share_target_group.share_id IS 'The quiz catalog share.';
COMMENT ON COLUMN ember_schema.federation_quiz_share_target_group.group_id IS 'A federation group the station is a member of.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_protocol_share_target_group
(
    share_id INT NOT NULL REFERENCES ember_schema.federation_protocol_share (id) ON DELETE CASCADE,
    group_id INT NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    PRIMARY KEY (share_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_federation_protocol_share_target_group_group
    ON ember_schema.federation_protocol_share_target_group (group_id);

COMMENT ON TABLE ember_schema.federation_protocol_share_target_group IS
    'The federation groups a test protocol is shared with, where its share is aimed at groups.';
COMMENT ON COLUMN ember_schema.federation_protocol_share_target_group.share_id IS 'The test protocol share.';
COMMENT ON COLUMN ember_schema.federation_protocol_share_target_group.group_id IS 'A federation group the station is a member of.';

CREATE TABLE IF NOT EXISTS ember_schema.federation_inventory_share_target_group
(
    share_id    INT  NOT NULL REFERENCES ember_schema.federation_inventory_share (id) ON DELETE CASCADE,
    group_id    INT  NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    share_grant TEXT NOT NULL DEFAULT 'GRANT' CHECK (share_grant IN ('GRANT', 'WITHHOLD')),
    PRIMARY KEY (share_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_federation_inventory_share_target_group_group
    ON ember_schema.federation_inventory_share_target_group (group_id);

COMMENT ON TABLE ember_schema.federation_inventory_share_target_group IS
    'The federation groups a lending rule is aimed at, each offering or holding back the gear of the rule''s level on its own. A partner the rule targets directly follows the rule''s own grant instead; between two groups the offer wins.';
COMMENT ON COLUMN ember_schema.federation_inventory_share_target_group.share_id IS 'The lending rule, which fixes the inventory, kind or piece it is about.';
COMMENT ON COLUMN ember_schema.federation_inventory_share_target_group.group_id IS 'A federation group the station is a member of.';
COMMENT ON COLUMN ember_schema.federation_inventory_share_target_group.share_grant IS 'GRANT offers the gear to the members of the group, WITHHOLD takes it back out of a wider offer for them.';

-- Boards can be shared with a federation group as well. Each group target carries its own access, like a partner
-- target; a partner the board targets directly keeps its own access, and between two groups the one granting
-- more decides.

CREATE TABLE IF NOT EXISTS ember_schema.federation_board_share_target_group
(
    share_id           INT  NOT NULL REFERENCES ember_schema.federation_board_share (id) ON DELETE CASCADE,
    group_id           INT  NOT NULL REFERENCES ember_schema.federation_group (id) ON DELETE CASCADE,
    share_mode         TEXT NOT NULL DEFAULT 'READ_ONLY' CHECK (share_mode IN ('READ_ONLY', 'FULL')),
    required_user_type TEXT NOT NULL DEFAULT 'MEMBER',
    PRIMARY KEY (share_id, group_id)
);

CREATE INDEX IF NOT EXISTS idx_federation_board_share_target_group_group
    ON ember_schema.federation_board_share_target_group (group_id);

COMMENT ON TABLE ember_schema.federation_board_share_target_group IS
    'The federation groups a board is shared with, each with the access its member stations get. A partner the board targets directly keeps its own access; between two groups the one granting more decides.';
COMMENT ON COLUMN ember_schema.federation_board_share_target_group.share_id IS 'The board share.';
COMMENT ON COLUMN ember_schema.federation_board_share_target_group.group_id IS 'A federation group the station is a member of.';
COMMENT ON COLUMN ember_schema.federation_board_share_target_group.share_mode IS 'READ_ONLY lets the members of the group read the board, FULL also lets them work on its tickets.';
COMMENT ON COLUMN ember_schema.federation_board_share_target_group.required_user_type IS 'The user type a member of a group station needs to see the board. MEMBER admits everybody.';

-- Hosting a live quiz on a projector is its own permission, so youth leaders can run one without test rights.

INSERT INTO ember_schema.station_permission (name)
VALUES ('QUIZ_LIVE_HOST')
ON CONFLICT (name) DO NOTHING;

-- A member may take back their own sign-up only until a withdrawal deadline; after it only whoever handles the
-- sign-ups withdraws them. The rule is kept beside the appointment, event group or template it belongs to, built
-- like the registration deadline.

CREATE TABLE IF NOT EXISTS ember_schema.event_withdrawal_deadline
(
    id                SERIAL PRIMARY KEY,
    event_id          INT REFERENCES ember_schema.station_event (id) ON DELETE CASCADE,
    event_group_id    INT REFERENCES ember_schema.event_group (id) ON DELETE CASCADE,
    event_template_id INT REFERENCES ember_schema.event_template (id) ON DELETE CASCADE,
    kind              TEXT NOT NULL CHECK (kind IN ('FIXED', 'RELATIVE')),
    deadline_at       TIMESTAMPTZ,
    offset_minutes    INT CHECK (offset_minutes >= 0),
    anchor            TEXT CHECK (anchor IN ('EXACT', 'MIDNIGHT')),
    CHECK (num_nonnulls(event_id, event_group_id, event_template_id) = 1),
    CHECK ((kind = 'FIXED' AND deadline_at IS NOT NULL AND offset_minutes IS NULL AND anchor IS NULL AND event_template_id IS NULL)
        OR (kind = 'RELATIVE' AND deadline_at IS NULL AND offset_minutes IS NOT NULL AND anchor IS NOT NULL))
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_event_withdrawal_deadline_event
    ON ember_schema.event_withdrawal_deadline (event_id) WHERE event_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_event_withdrawal_deadline_group
    ON ember_schema.event_withdrawal_deadline (event_group_id) WHERE event_group_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_event_withdrawal_deadline_template
    ON ember_schema.event_withdrawal_deadline (event_template_id) WHERE event_template_id IS NOT NULL;

COMMENT ON TABLE ember_schema.event_withdrawal_deadline IS
    'Until when a member takes back their own confirmed sign-up. After it only whoever handles the sign-ups withdraws them. No row means a member may always withdraw.';
COMMENT ON COLUMN ember_schema.event_withdrawal_deadline.id IS 'The rule.';
COMMENT ON COLUMN ember_schema.event_withdrawal_deadline.event_id IS 'The appointment the rule holds for, every date of it.';
COMMENT ON COLUMN ember_schema.event_withdrawal_deadline.event_group_id IS 'The event group the rule holds for, placed before its first part.';
COMMENT ON COLUMN ember_schema.event_withdrawal_deadline.event_template_id IS 'The template whose appointments start with the rule.';
COMMENT ON COLUMN ember_schema.event_withdrawal_deadline.kind IS 'FIXED closes at one instant, RELATIVE a span before the start of each date.';
COMMENT ON COLUMN ember_schema.event_withdrawal_deadline.deadline_at IS 'The instant a FIXED deadline closes at.';
COMMENT ON COLUMN ember_schema.event_withdrawal_deadline.offset_minutes IS 'How many minutes before the start a RELATIVE deadline lies.';
COMMENT ON COLUMN ember_schema.event_withdrawal_deadline.anchor IS 'EXACT closes exactly the span before the start, MIDNIGHT at the midnight beginning the day the span lands on.';

-- A fee for an appointment may be asked from a day on, so parents' money does not sit on the account for months.
-- Before that day members see the fee and when it will be asked, but no way to pay it.

ALTER TABLE ember_schema.finance_dues_plan
    ADD COLUMN IF NOT EXISTS requested_from      DATE,
    ADD COLUMN IF NOT EXISTS requested_sent_at   TIMESTAMPTZ;

COMMENT ON COLUMN ember_schema.finance_dues_plan.requested_from IS
    'The day from which the fee is asked of its payers. Before it they see the fee without the way to pay it, and it counts as neither open nor overdue. NULL asks it from the start.';
COMMENT ON COLUMN ember_schema.finance_dues_plan.requested_sent_at IS
    'When the payers were told that the fee is now asked, so they are told once. NULL while it is not asked yet or was asked from the start.';

-- A member may report open dues as paid, which takes them off their list of things to do. The treasurer confirms the
-- payment by booking it; the report changes nothing about what is owed.

ALTER TABLE ember_schema.finance_dues_entry
    ADD COLUMN IF NOT EXISTS reported_paid_at TIMESTAMPTZ;

COMMENT ON COLUMN ember_schema.finance_dues_entry.reported_paid_at IS
    'When the member, or somebody who looks after them, reported the dues as paid. It only takes them off the member''s list of things to do and shows the treasurer the report; the dues stay open until the payment is booked. NULL while nothing was reported.';

-- A fee of an event group follows the group's sign-ups, whichever of its appointments a member chose. Fees of single
-- appointments of the group stay fees of those appointments.

ALTER TABLE ember_schema.finance_dues_plan
    ADD COLUMN IF NOT EXISTS source_group_id INTEGER REFERENCES ember_schema.event_group (id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_finance_dues_plan_source_group
    ON ember_schema.finance_dues_plan (source_group_id) WHERE source_group_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.finance_dues_plan.source_group_id IS
    'References the event group whose accepted sign-ups the plan follows as a payment request, whichever of its appointments each member chose; NULL for a plan following an appointment or none. NULL again once the event group is removed; the entries stay.';

CREATE OR REPLACE FUNCTION ember_schema.finance_dues_report_settle() RETURNS TRIGGER AS
$$
DECLARE
    changed_claim INTEGER := CASE WHEN TG_OP = 'DELETE' THEN OLD.claim_id ELSE NEW.claim_id END;
BEGIN
    UPDATE ember_schema.finance_dues_entry d
    SET reported_paid_at = NULL
    FROM ember_schema.finance_claim c
    WHERE c.id = changed_claim
      AND c.dues_entry_id = d.id
      AND d.reported_paid_at IS NOT NULL;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

COMMENT ON FUNCTION ember_schema.finance_dues_report_settle() IS
    'Clears a member''s report that dues are paid once a payment on them is booked or undone, so the member sees what is still open again and the treasurer no longer sees a report the books have answered.';

CREATE TRIGGER finance_dues_report_settle_payment
    AFTER INSERT OR DELETE
    ON ember_schema.finance_claim_payment
    FOR EACH ROW
EXECUTE FUNCTION ember_schema.finance_dues_report_settle();

CREATE TRIGGER finance_dues_report_settle_reported_payment
    AFTER INSERT OR DELETE
    ON ember_schema.finance_claim_reported_payment
    FOR EACH ROW
EXECUTE FUNCTION ember_schema.finance_dues_report_settle();

-- A member group can look after single profile fields: it reads them, and where allowed writes them, without reading the rest of anybody's profile.
-- MEMBER_LIST shows who the members are and nothing of their profiles. MEMBER_READ implies it in the permission enum, so every holder of MEMBER_READ keeps what it has.

INSERT INTO ember_schema.station_permission (name)
VALUES ('MEMBER_LIST')
ON CONFLICT (name) DO NOTHING;

CREATE TABLE ember_schema.profile_field_group_access
(
    field_id INT  NOT NULL REFERENCES ember_schema.profile_field (id) ON DELETE CASCADE,
    group_id INT  NOT NULL REFERENCES ember_schema.member_group (id) ON DELETE CASCADE,
    access   TEXT NOT NULL CHECK (access IN ('READ', 'EDIT')),
    PRIMARY KEY (field_id, group_id)
);

CREATE INDEX idx_profile_field_group_access_group
    ON ember_schema.profile_field_group_access (group_id);

COMMENT ON TABLE ember_schema.profile_field_group_access IS
    'Member groups that look after a profile field: they read its answers of every member it is asked of, and with EDIT write them, without reading the rest of the profile.';
COMMENT ON COLUMN ember_schema.profile_field_group_access.field_id IS 'The station profile field the group looks after.';
COMMENT ON COLUMN ember_schema.profile_field_group_access.group_id IS 'The member group looking after it, of the same station as the field.';
COMMENT ON COLUMN ember_schema.profile_field_group_access.access IS 'READ to read the answers, EDIT to read and write them.';

-- A check field and a check box of an uploaded form can be ticked by a condition, so three boxes bound to the same
-- answer tick exactly one of them, and a box can stand for "neither of these".

ALTER TABLE ember_schema.document_template_field
    ADD COLUMN IF NOT EXISTS check_condition TEXT NULL;

ALTER TABLE ember_schema.document_template_form_binding
    ADD COLUMN IF NOT EXISTS check_condition TEXT NULL;

COMMENT ON COLUMN ember_schema.document_template_field.check_condition IS
    'For a check field: the formula over the template''s placeholders that prints the cross where it holds, such as member.gender == "divers". NULL prints the cross where the filled text means yes.';
COMMENT ON COLUMN ember_schema.document_template_form_binding.check_condition IS
    'For a check box: the formula over the template''s placeholders that ticks the box where it holds. NULL ticks it where the filled text means yes.';

-- Waiting-list formulas no longer paste the values of fields into their text, so a field written in quotes, as in
-- "[Erfahrung]" == "fortgeschritten", would now be the words in the quotes. Such a field loses its quotes once.

UPDATE ember_schema.waiting_list
SET scoring_formula = regexp_replace(scoring_formula, '"(\[[^]"]*\])"', '\1', 'g')
WHERE scoring_formula ~ '"\[[^]"]*\]"';

-- The pronouns of a gender field's answer gain the salutation before the surname. An answer whose words are those
-- of a predefined answer takes its salutation (Frau, Herr, Ms, Mr); any other answer takes none, so nothing stands
-- before its surname.

CREATE OR REPLACE FUNCTION pg_temp.with_salutations(pronouns JSONB) RETURNS JSONB AS
$$
SELECT COALESCE(jsonb_object_agg(answer.key, CASE WHEN jsonb_typeof(answer.value) <> 'object' THEN answer.value ELSE (
    SELECT COALESCE(jsonb_object_agg(language.key,
        CASE
            WHEN jsonb_typeof(language.value) <> 'object' OR language.value ? 'salutation' THEN language.value
            ELSE language.value || jsonb_build_object('salutation',
                CASE
                    WHEN language.key = 'de' AND language.value ->> 'subject' = 'sie'
                        AND language.value ->> 'possessive' = 'ihr' THEN 'Frau'
                    WHEN language.key = 'de' AND language.value ->> 'subject' = 'er'
                        AND language.value ->> 'possessive' = 'sein' THEN 'Herr'
                    WHEN language.key = 'en' AND language.value ->> 'subject' = 'she' THEN 'Ms'
                    WHEN language.key = 'en' AND language.value ->> 'subject' = 'he' THEN 'Mr'
                END)
        END), '{}'::JSONB)
    FROM jsonb_each(answer.value) AS language) END), '{}'::JSONB)
FROM jsonb_each(pronouns) AS answer;
$$ LANGUAGE sql IMMUTABLE;

UPDATE ember_schema.profile_field
SET config = jsonb_set(config, '{pronouns}', pg_temp.with_salutations(config -> 'pronouns'))
WHERE field_type = 'GENDER'
  AND jsonb_typeof(config -> 'pronouns') = 'object';

UPDATE ember_schema.cluster_profile_field
SET config = jsonb_set(config, '{pronouns}', pg_temp.with_salutations(config -> 'pronouns'))
WHERE field_type = 'GENDER'
  AND jsonb_typeof(config -> 'pronouns') = 'object';

-- A document can read the values of the issuer and of whoever creates it like those of the member and the
-- guardians, and records them among the people whose data it holds.

ALTER TABLE ember_schema.document_generation_subject
    DROP CONSTRAINT IF EXISTS document_generation_subject_role_check;

ALTER TABLE ember_schema.document_generation_subject
    ADD CONSTRAINT document_generation_subject_role_check CHECK (role IN ('MEMBER', 'GUARDIAN', 'ISSUER', 'CREATOR'));

COMMENT ON COLUMN ember_schema.document_generation_subject.role IS
    'MEMBER for the member the document is about, GUARDIAN for a guardian, ISSUER for the issuer and CREATOR for whoever created it, where the document holds their data.';

-- A waiting list can give everybody it takes in a tag, next to its join group.

ALTER TABLE ember_schema.waiting_list
    ADD COLUMN join_tag_id INT REFERENCES ember_schema.user_tag (id) ON DELETE SET NULL;

COMMENT ON COLUMN ember_schema.waiting_list.join_tag_id IS 'Tag given to members when they join the station from this list.';

-- A member can suggest a new answer to a profile field they may only read, with a note and a document, and
-- whoever writes that field for them approves or denies it. Whether a field takes suggestions is in its config;
-- an assignment may decide otherwise for its own audience.

ALTER TABLE ember_schema.profile_field_assignment
    ADD COLUMN suggestable_override BOOLEAN NULL;

COMMENT ON COLUMN ember_schema.profile_field_assignment.suggestable_override IS
    'Whether this audience may suggest a new answer to the field while it is read-only for them, where that differs from the definition. NULL means the definition decides.';

CREATE TABLE ember_schema.profile_field_suggestion
(
    id           SERIAL PRIMARY KEY,
    field_id     INT         NOT NULL REFERENCES ember_schema.profile_field (id) ON DELETE CASCADE,
    member_id    INT         NOT NULL REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    value        TEXT        NOT NULL,
    note         TEXT        NULL,
    suggested_by INT         NULL REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    suggested_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    decided_by   INT         NULL REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    decided_at   TIMESTAMPTZ NULL,
    outcome      TEXT        NULL CHECK (outcome IN ('APPROVED', 'DENIED', 'WITHDRAWN', 'REPLACED')),
    reason       TEXT        NULL,
    CHECK ((decided_at IS NULL) = (outcome IS NULL))
);

CREATE UNIQUE INDEX idx_profile_field_suggestion_open
    ON ember_schema.profile_field_suggestion (field_id, member_id)
    WHERE decided_at IS NULL;

CREATE INDEX idx_profile_field_suggestion_member
    ON ember_schema.profile_field_suggestion (member_id);

COMMENT ON TABLE ember_schema.profile_field_suggestion IS
    'A new answer to a read-only profile field, suggested by the member or their guardian and waiting for somebody who writes that field. The answer only changes once a suggestion is approved; a newer suggestion closes the open one as replaced, so nobody approves a value they did not see.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion.id IS 'Primary key.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion.field_id IS 'The station profile field the answer belongs to.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion.member_id IS 'The member whose answer is to change.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion.value IS 'The suggested answer, as the profile form sends an answer; written through the same path once approved.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion.note IS 'A note from whoever suggested it, shown to the people deciding; optional.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion.suggested_by IS 'The member who suggested it, the member themselves or a guardian; null once that member is gone.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion.suggested_at IS 'When it was suggested.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion.decided_by IS 'The member who approved or denied it; null while open, for a withdrawal or replacement, and once that member is gone.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion.decided_at IS 'When it was approved, denied, withdrawn or replaced; null while it is open.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion.outcome IS 'APPROVED, DENIED, WITHDRAWN, or REPLACED by a newer suggestion for the same answer; null while the suggestion is open.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion.reason IS 'Why a suggestion was denied, shown to the member in the notification; optional.';

CREATE TABLE ember_schema.profile_field_suggestion_file
(
    suggestion_id INT    NOT NULL PRIMARY KEY REFERENCES ember_schema.profile_field_suggestion (id) ON DELETE CASCADE,
    file_name     TEXT   NOT NULL,
    mime_type     TEXT   NOT NULL,
    size_bytes    BIGINT NOT NULL
);

COMMENT ON TABLE ember_schema.profile_field_suggestion_file IS
    'The document handed in with an open suggestion, such as a scan of a renewed card. Filed among the member''s documents once the suggestion is approved, deleted otherwise.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion_file.suggestion_id IS 'The suggestion the document belongs to.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion_file.file_name IS 'The name the file arrived under.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion_file.mime_type IS 'The type the file is kept as.';
COMMENT ON COLUMN ember_schema.profile_field_suggestion_file.size_bytes IS 'The size of the file in bytes.';

-- A test manager can exempt one person from a test's practical part, for example somebody making the test up at home. The exemption belongs to the person on that test, so it holds before the attempt starts.
CREATE TABLE ember_schema.quiz_test_practical_exemption
(
    test_id   INT NOT NULL REFERENCES ember_schema.quiz_test (id) ON DELETE CASCADE,
    member_id INT NOT NULL REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    PRIMARY KEY (test_id, member_id)
);

COMMENT ON TABLE ember_schema.quiz_test_practical_exemption IS
    'The members a test''s practical part is waived for. Their attempt is judged on the theory alone and does not join the practical run.';
COMMENT ON COLUMN ember_schema.quiz_test_practical_exemption.test_id IS 'The test whose practical part is waived.';
COMMENT ON COLUMN ember_schema.quiz_test_practical_exemption.member_id IS 'The member it is waived for.';

-- The AI agent works through a task as the member who started it, asking the model and running the tools it calls. A run keeps what it was asked and how it ended, its steps keep the trace shown while it goes on. Runs are deleted after 30 days; what the agent used stays summed per month.
CREATE TABLE ember_schema.agent_run
(
    id             SERIAL PRIMARY KEY,
    station_id     INT         NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    member_id      INT         NOT NULL REFERENCES ember_schema.station_member (id) ON DELETE CASCADE,
    toolset        TEXT        NOT NULL,
    input          JSONB       NOT NULL,
    vendor         TEXT        NOT NULL,
    model          TEXT        NOT NULL,
    status         TEXT        NOT NULL DEFAULT 'RUNNING'
        CHECK (status IN ('RUNNING', 'FINISHED', 'STOPPED', 'CUT_SHORT', 'FAILED', 'BROKEN_OFF')),
    limits_reached TEXT[]      NOT NULL DEFAULT '{}',
    summary        TEXT        NOT NULL DEFAULT '',
    input_tokens   BIGINT      NOT NULL DEFAULT 0,
    output_tokens  BIGINT      NOT NULL DEFAULT 0,
    started_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at    TIMESTAMPTZ
);

CREATE UNIQUE INDEX agent_run_one_running_per_member ON ember_schema.agent_run (member_id) WHERE status = 'RUNNING';
CREATE INDEX agent_run_member_started ON ember_schema.agent_run (member_id, started_at DESC);

COMMENT ON TABLE ember_schema.agent_run IS
    'One task the AI agent worked through for a member, with how it ended and the tokens it used. A member has at most one run going at a time.';
COMMENT ON COLUMN ember_schema.agent_run.station_id IS 'The station the run belongs to.';
COMMENT ON COLUMN ember_schema.agent_run.member_id IS 'The member who started the run and whose rights the agent acted with.';
COMMENT ON COLUMN ember_schema.agent_run.toolset IS 'Which kind of task the run is, such as QUESTIONS, deciding the tools and instructions it got.';
COMMENT ON COLUMN ember_schema.agent_run.input IS 'What the member asked for in the start dialog: the topic, the documents and the options.';
COMMENT ON COLUMN ember_schema.agent_run.vendor IS 'The AI provider the run talked to.';
COMMENT ON COLUMN ember_schema.agent_run.model IS 'The model of the provider the run talked to.';
COMMENT ON COLUMN ember_schema.agent_run.status IS 'RUNNING while it goes on; FINISHED, STOPPED by the member, CUT_SHORT by a limit, FAILED at the provider, or BROKEN_OFF by a server restart.';
COMMENT ON COLUMN ember_schema.agent_run.limits_reached IS 'The limits the run reached: TURNS, TIME or READING.';
COMMENT ON COLUMN ember_schema.agent_run.summary IS 'What the agent wrote at the end about what it covered and what it left out.';
COMMENT ON COLUMN ember_schema.agent_run.input_tokens IS 'The tokens sent to the model, as the provider reported them.';
COMMENT ON COLUMN ember_schema.agent_run.output_tokens IS 'The tokens the model wrote, as the provider reported them.';
COMMENT ON COLUMN ember_schema.agent_run.started_at IS 'When the run was started.';
COMMENT ON COLUMN ember_schema.agent_run.finished_at IS 'When the run ended; null while it goes on.';

CREATE TABLE ember_schema.agent_step
(
    id         SERIAL PRIMARY KEY,
    run_id     INT         NOT NULL REFERENCES ember_schema.agent_run (id) ON DELETE CASCADE,
    position   INT         NOT NULL,
    kind       TEXT        NOT NULL
        CHECK (kind IN ('THOUGHT', 'TOOL_CALL', 'TOOL_RESULT', 'PROPOSAL', 'PENDING_ACTION', 'ERROR')),
    tool       TEXT,
    details    JSONB       NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (run_id, position)
);

COMMENT ON TABLE ember_schema.agent_step IS
    'One step in the trace of an agent run, shown as a timeline on the run page while the run goes on.';
COMMENT ON COLUMN ember_schema.agent_step.run_id IS 'The run the step belongs to.';
COMMENT ON COLUMN ember_schema.agent_step.position IS 'Where the step stands in the run, counted from 1.';
COMMENT ON COLUMN ember_schema.agent_step.kind IS 'THOUGHT for text of the model, TOOL_CALL and TOOL_RESULT for a tool, PROPOSAL for something to review, PENDING_ACTION for a change waiting for confirmation, ERROR for a failure.';
COMMENT ON COLUMN ember_schema.agent_step.tool IS 'The tool the step belongs to; null for text and failures of the model.';
COMMENT ON COLUMN ember_schema.agent_step.details IS 'What the run page shows of the step: the arguments of a call, a summary of a result, a proposal. Never the full text a tool handed the model.';
COMMENT ON COLUMN ember_schema.agent_step.created_at IS 'When the step was recorded.';

CREATE TABLE ember_schema.agent_action
(
    run_id     INT         NOT NULL REFERENCES ember_schema.agent_run (id) ON DELETE CASCADE,
    position   INT         NOT NULL,
    tool       TEXT        NOT NULL,
    payload    JSONB       NOT NULL,
    state      TEXT        NOT NULL DEFAULT 'PENDING' CHECK (state IN ('PENDING', 'CONFIRMED', 'REJECTED')),
    result     JSONB,
    decided_at TIMESTAMPTZ,
    PRIMARY KEY (run_id, position)
);

COMMENT ON TABLE ember_schema.agent_action IS
    'A change a write tool of the agent asked for, such as creating a wiki article. It happens only once the member who started the run confirms it on the run page, possibly edited.';
COMMENT ON COLUMN ember_schema.agent_action.run_id IS 'The run the change was asked for in.';
COMMENT ON COLUMN ember_schema.agent_action.position IS 'The position of the step in the run''s trace that holds the change.';
COMMENT ON COLUMN ember_schema.agent_action.tool IS 'The tool that asked for the change, which decides how it is carried out.';
COMMENT ON COLUMN ember_schema.agent_action.payload IS 'The change as the agent asked for it, replaced by the member''s edit when it is confirmed.';
COMMENT ON COLUMN ember_schema.agent_action.state IS 'PENDING until the member decides; CONFIRMED once carried out, REJECTED when turned down.';
COMMENT ON COLUMN ember_schema.agent_action.result IS 'What carrying out the change produced, such as the id of the created article; null until confirmed.';
COMMENT ON COLUMN ember_schema.agent_action.decided_at IS 'When the member confirmed or rejected the change; null while it waits.';

CREATE TABLE ember_schema.agent_usage
(
    station_id    INT    NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    month         DATE   NOT NULL,
    runs          INT    NOT NULL DEFAULT 0,
    input_tokens  BIGINT NOT NULL DEFAULT 0,
    output_tokens BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (station_id, month)
);

COMMENT ON TABLE ember_schema.agent_usage IS
    'What the AI agent used at a station per month, kept after the runs themselves are deleted, so a station sees what its agent use costs.';
COMMENT ON COLUMN ember_schema.agent_usage.station_id IS 'The station the usage belongs to.';
COMMENT ON COLUMN ember_schema.agent_usage.month IS 'The first day of the month the usage falls in.';
COMMENT ON COLUMN ember_schema.agent_usage.runs IS 'How many runs were started in the month.';
COMMENT ON COLUMN ember_schema.agent_usage.input_tokens IS 'The tokens sent to models in the month.';
COMMENT ON COLUMN ember_schema.agent_usage.output_tokens IS 'The tokens models wrote in the month.';

INSERT INTO ember_schema.station_permission (name)
VALUES ('AI_AGENT_QUESTIONS')
ON CONFLICT (name) DO NOTHING;

-- A question the AI agent wrote keeps the wiki passages it rests on, so a person checking it sees where it comes from and the AI check reads them too.
CREATE TABLE ember_schema.quiz_question_source_ref
(
    id                  SERIAL PRIMARY KEY,
    question_id         INT  NOT NULL REFERENCES ember_schema.quiz_question (id) ON DELETE CASCADE,
    position            INT  NOT NULL,
    kb_file_id          INT REFERENCES ember_schema.kb_file (id) ON DELETE SET NULL,
    partner_station_uid UUID,
    partner_file_id     INT,
    document_title      TEXT NOT NULL,
    file_version        INT,
    station_name        TEXT,
    excerpt             TEXT NOT NULL,
    UNIQUE (question_id, position)
);

COMMENT ON TABLE ember_schema.quiz_question_source_ref IS
    'The wiki passages a question rests on, kept when a question the AI agent proposed is saved. A source whose document is deleted stays as its title and passage.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.question_id IS 'The question the source belongs to.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.position IS 'Where the source stands among the question''s sources, counted from 1.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.kb_file_id IS 'The station''s own wiki document; null for a partner''s document or once the document is deleted.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.partner_station_uid IS 'The partner station sharing the document; null for one of the station''s own.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.partner_file_id IS 'The document''s number at the partner station; null for one of the station''s own.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.document_title IS 'The document''s title when the question was written.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.file_version IS 'The document''s version when the question was written; null where none is known.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.station_name IS 'The name of the partner station sharing the document; null for one of the station''s own.';
COMMENT ON COLUMN ember_schema.quiz_question_source_ref.excerpt IS 'The passage of the document the question rests on.';

ALTER TABLE ember_schema.kb_file
    ADD COLUMN IF NOT EXISTS ai_generated BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN ember_schema.kb_file.ai_generated IS
    'Whether the AI agent wrote or last changed the article and no person has edited it or marked it as checked since.';

CREATE TABLE ember_schema.agent_convention
(
    station_id   INT  NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    toolset      TEXT NOT NULL,
    document_ref TEXT NOT NULL,
    PRIMARY KEY (station_id, toolset)
);

COMMENT ON TABLE ember_schema.agent_convention IS
    'The wiki document a station preselects as the convention for a kind of agent task, holding its rules for such texts.';
COMMENT ON COLUMN ember_schema.agent_convention.station_id IS 'The station the default belongs to.';
COMMENT ON COLUMN ember_schema.agent_convention.toolset IS 'The kind of agent task the default is for.';
COMMENT ON COLUMN ember_schema.agent_convention.document_ref IS
    'The document as the agent names it: wiki:<id> for one of the station''s own, partner:<uuid>:<id> for a partner''s.';

INSERT INTO ember_schema.station_permission (name)
VALUES ('AI_AGENT_WIKI')
ON CONFLICT (name) DO NOTHING;
