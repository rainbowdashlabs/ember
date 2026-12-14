-- The public site of a station lists its built-in pages beside its own pages. Each built-in page can carry its own name and its place in that order, and remembers the value its switch goes back to when it is shown again.

CREATE TABLE ember_schema.station_public_section
(
    station_id    INTEGER NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    section       TEXT    NOT NULL CHECK (section IN ('CALENDAR', 'KNOWLEDGE_BASE', 'BLOG', 'WAITING_LIST', 'RENTAL', 'SEAL')),
    title         TEXT,
    sort_order    INTEGER,
    restore_value TEXT,
    PRIMARY KEY (station_id, section)
);

COMMENT ON TABLE ember_schema.station_public_section IS
    'What a station set for a built-in page of its public site: its own name, its place among the top-level pages, and the value its switch goes back to when it is shown again. One row per station and built-in page, written on its first change.';
COMMENT ON COLUMN ember_schema.station_public_section.station_id IS 'References the station whose public site this is.';
COMMENT ON COLUMN ember_schema.station_public_section.section IS 'The built-in page: blog, calendar, wiki, rental, waiting list or seal.';
COMMENT ON COLUMN ember_schema.station_public_section.title IS 'The name the station gave the built-in page; NULL shows the default name.';
COMMENT ON COLUMN ember_schema.station_public_section.sort_order IS 'The place among the top-level pages, in the same order as station_page.sort_order; NULL while it was never moved, which puts it after the pages.';
COMMENT ON COLUMN ember_schema.station_public_section.restore_value IS 'The value the switch of the built-in page goes back to when it is shown again; today the last wiki mode other than OFF.';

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

-- Lending: the loans, their messages, the share rules and the blocks belong to lending itself, whoever borrows,
-- and lose the federation prefix. Indexes, sequences and constraints follow the names of their tables.

ALTER TABLE ember_schema.federation_lending_request RENAME TO lending_request;
ALTER TABLE ember_schema.federation_lending_request_item RENAME TO lending_request_item;
ALTER TABLE ember_schema.federation_lending_request_item_assignment RENAME TO lending_request_item_assignment;
ALTER TABLE ember_schema.federation_lending_message RENAME TO lending_message;
ALTER TABLE ember_schema.federation_inventory_share RENAME TO inventory_share;
ALTER TABLE ember_schema.federation_inventory_share_target RENAME TO inventory_share_target;
ALTER TABLE ember_schema.federation_inventory_share_target_group RENAME TO inventory_share_target_group;
ALTER TABLE ember_schema.federation_inventory_block RENAME TO inventory_block;
ALTER TABLE ember_schema.federation_inventory_block_item RENAME TO inventory_block_item;

DO
$$
    DECLARE
        object RECORD;
    BEGIN
        FOR object IN
            SELECT c.relname, c.relkind
            FROM pg_class c
                     JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE n.nspname = 'ember_schema'
              AND c.relkind IN ('i', 'S')
              AND c.relname ~ '^(idx_|uq_)?federation_(lending_|inventory_share|inventory_block)'
            LOOP
                EXECUTE format('ALTER %s ember_schema.%I RENAME TO %I',
                               CASE object.relkind WHEN 'i' THEN 'INDEX' ELSE 'SEQUENCE' END,
                               object.relname,
                               regexp_replace(object.relname, '^(idx_|uq_)?federation_', '\1'));
            END LOOP;
        FOR object IN
            SELECT con.conname, con.conrelid::REGCLASS AS owner
            FROM pg_constraint con
                     JOIN pg_namespace n ON n.oid = con.connamespace
            WHERE n.nspname = 'ember_schema'
              AND con.conname ~ '^(idx_|uq_)?federation_(lending_|inventory_share|inventory_block)'
            LOOP
                EXECUTE format('ALTER TABLE %s RENAME CONSTRAINT %I TO %I',
                               object.owner,
                               object.conname,
                               regexp_replace(object.conname, '^(idx_|uq_)?federation_', '\1'));
            END LOOP;
    END
$$;

CREATE OR REPLACE FUNCTION ember_schema.inventory_block_drop_emptied() RETURNS TRIGGER AS
$$
BEGIN
    DELETE
    FROM ember_schema.inventory_block b
    WHERE b.id = OLD.block_id
      AND NOT EXISTS (SELECT 1 FROM ember_schema.inventory_block_item bi WHERE bi.block_id = OLD.block_id);
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER federation_inventory_block_drop_emptied ON ember_schema.inventory_block_item;
DROP FUNCTION ember_schema.federation_inventory_block_drop_emptied();

CREATE TRIGGER inventory_block_drop_emptied
    AFTER DELETE
    ON ember_schema.inventory_block_item
    FOR EACH ROW
EXECUTE FUNCTION ember_schema.inventory_block_drop_emptied();

COMMENT ON TABLE ember_schema.lending_request IS
    'A loan of the station that lends, from the request through handing over to the return.';
COMMENT ON COLUMN ember_schema.lending_request.status IS
    'Where the loan stands: REQUESTED, APPROVED, DECLINED, LENT, RETURNED or CLOSED.';
COMMENT ON TABLE ember_schema.lending_request_item IS 'One line of a loan: a piece, a number of a kind or a number out of an inventory.';
COMMENT ON TABLE ember_schema.lending_message IS 'A message written on a loan.';
COMMENT ON TABLE ember_schema.inventory_share IS 'A rule of what a station lends: an inventory, a kind or a piece, granted or withheld.';
COMMENT ON COLUMN ember_schema.inventory_share.inventory_id IS
    'The inventory the rule covers. Exactly one of inventory_id, art_id and item_id is set.';
COMMENT ON TABLE ember_schema.inventory_share_target IS 'A partner station a share rule names.';
COMMENT ON TABLE ember_schema.inventory_block IS 'Days on which gear is held back from lending.';

-- Lending: sharing levels and terms per level. Every rule so far was one for partner stations.

ALTER TABLE ember_schema.inventory_share
    ADD COLUMN audience TEXT NOT NULL DEFAULT 'PARTNERS',
    ADD CONSTRAINT inventory_share_audience CHECK (audience IN ('PARTNERS', 'MEMBERS', 'PUBLIC')),
    ADD CONSTRAINT inventory_share_names_partners_only CHECK (audience = 'PARTNERS' OR share_scope = 'ALL_PARTNERS');

DROP INDEX ember_schema.uq_inventory_share_inventory;
DROP INDEX ember_schema.uq_inventory_share_art;
DROP INDEX ember_schema.uq_inventory_share_item;

CREATE UNIQUE INDEX uq_inventory_share_inventory
    ON ember_schema.inventory_share (station_id, audience, inventory_id)
    WHERE inventory_id IS NOT NULL;
CREATE UNIQUE INDEX uq_inventory_share_art
    ON ember_schema.inventory_share (station_id, audience, art_id)
    WHERE art_id IS NOT NULL;
CREATE UNIQUE INDEX uq_inventory_share_item
    ON ember_schema.inventory_share (station_id, audience, item_id)
    WHERE item_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.inventory_share.audience IS
    'Who the rule is for: PARTNERS (partner stations), MEMBERS (the station''s members) or PUBLIC (guests). The levels are independent. Only PARTNERS rules name single partners or groups.';

CREATE TABLE ember_schema.lending_terms
(
    id              SERIAL PRIMARY KEY,
    station_id      INTEGER NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    audience        TEXT    NOT NULL,
    inventory_id    INTEGER NULL REFERENCES ember_schema.inventory (id) ON DELETE CASCADE,
    art_id          INTEGER NULL REFERENCES ember_schema.inventory_art (id) ON DELETE CASCADE,
    item_id         INTEGER NULL REFERENCES ember_schema.inventory_item (id) ON DELETE CASCADE,
    price_cents     INTEGER NULL,
    price_unit      TEXT    NULL,
    price_note      TEXT    NULL,
    max_per_request INTEGER NULL,
    position        INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT lending_terms_audience CHECK (audience IN ('MEMBERS', 'PUBLIC')),
    CONSTRAINT lending_terms_one_level CHECK (num_nonnulls(inventory_id, art_id, item_id) = 1),
    CONSTRAINT lending_terms_price CHECK (price_cents IS NULL OR price_cents >= 0),
    CONSTRAINT lending_terms_unit CHECK (price_unit IN ('PER_RENTAL', 'PER_DAY', 'PER_WEEKEND')),
    CONSTRAINT lending_terms_priced CHECK ((price_cents IS NULL) = (price_unit IS NULL)),
    CONSTRAINT lending_terms_max CHECK (max_per_request IS NULL OR max_per_request > 0)
);

CREATE UNIQUE INDEX uq_lending_terms_inventory
    ON ember_schema.lending_terms (station_id, audience, inventory_id)
    WHERE inventory_id IS NOT NULL;
CREATE UNIQUE INDEX uq_lending_terms_art
    ON ember_schema.lending_terms (station_id, audience, art_id)
    WHERE art_id IS NOT NULL;
CREATE UNIQUE INDEX uq_lending_terms_item
    ON ember_schema.lending_terms (station_id, audience, item_id)
    WHERE item_id IS NOT NULL;
CREATE INDEX idx_lending_terms_art ON ember_schema.lending_terms (art_id) WHERE art_id IS NOT NULL;
CREATE INDEX idx_lending_terms_item ON ember_schema.lending_terms (item_id) WHERE item_id IS NOT NULL;
CREATE INDEX idx_lending_terms_inventory ON ember_schema.lending_terms (inventory_id) WHERE inventory_id IS NOT NULL;

COMMENT ON TABLE ember_schema.lending_terms IS
    'What members or guests pay and may ask for at most, for an inventory, a kind or a piece. The most specific row of a level wins. No row means no price is shown. Partner stations get no terms.';
COMMENT ON COLUMN ember_schema.lending_terms.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.lending_terms.station_id IS 'References the station that lends.';
COMMENT ON COLUMN ember_schema.lending_terms.audience IS 'Whose terms these are: MEMBERS or PUBLIC.';
COMMENT ON COLUMN ember_schema.lending_terms.inventory_id IS 'References the inventory the terms cover, or NULL.';
COMMENT ON COLUMN ember_schema.lending_terms.art_id IS 'References the kind the terms cover, or NULL.';
COMMENT ON COLUMN ember_schema.lending_terms.item_id IS 'References the single piece the terms cover, or NULL.';
COMMENT ON COLUMN ember_schema.lending_terms.price_cents IS 'The price in cents, informational only. NULL for no price.';
COMMENT ON COLUMN ember_schema.lending_terms.price_unit IS 'What the price is for: PER_RENTAL, PER_DAY or PER_WEEKEND. NULL exactly when there is no price.';
COMMENT ON COLUMN ember_schema.lending_terms.price_note IS 'A note shown with the price, such as a deposit to bring in cash, or NULL.';
COMMENT ON COLUMN ember_schema.lending_terms.max_per_request IS 'How many may be asked for in one request at most, or NULL for no limit.';
COMMENT ON COLUMN ember_schema.lending_terms.position IS 'Where the gear stands in the list shown to this level, lowest first.';

-- Lending: one loan model for stations, members and guests

ALTER TABLE ember_schema.lending_request
    ALTER COLUMN requesting_station_uid DROP NOT NULL,
    ADD COLUMN borrower_kind      TEXT    NOT NULL DEFAULT 'STATION',
    ADD COLUMN borrower_member_id INTEGER NULL REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    ADD COLUMN borrower_guest_id  INTEGER NULL,
    ADD COLUMN borrower_name      TEXT    NULL,
    ADD COLUMN estimate_cents     INTEGER NULL,
    ADD CONSTRAINT lending_request_borrower_kind CHECK (borrower_kind IN ('STATION', 'MEMBER', 'GUEST')),
    ADD CONSTRAINT lending_request_borrower CHECK (
        CASE borrower_kind
            WHEN 'STATION' THEN requesting_station_uid IS NOT NULL
                AND borrower_member_id IS NULL
                AND borrower_guest_id IS NULL
            WHEN 'MEMBER' THEN requesting_station_uid IS NULL
                AND borrower_guest_id IS NULL
                AND borrower_name IS NOT NULL
            WHEN 'GUEST' THEN requesting_station_uid IS NULL
                AND borrower_member_id IS NULL
                AND borrower_name IS NOT NULL
            END),
    ADD CONSTRAINT lending_request_estimate CHECK (estimate_cents IS NULL OR estimate_cents >= 0);

CREATE INDEX idx_lending_request_borrower_member
    ON ember_schema.lending_request (borrower_member_id)
    WHERE borrower_member_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.lending_request.requesting_station_uid IS
    'The station that borrows, by its uid, for a loan to a station. NULL for a loan to a member or a guest.';
COMMENT ON COLUMN ember_schema.lending_request.borrower_kind IS
    'Who borrows: STATION (a station, named by requesting_station_uid), MEMBER (a member of the lending station) or GUEST (somebody from outside).';
COMMENT ON COLUMN ember_schema.lending_request.borrower_member_id IS
    'References the member who borrows, for a loan to a member. NULL for other loans and once the member is deleted.';
COMMENT ON COLUMN ember_schema.lending_request.borrower_guest_id IS
    'The guest who borrows, for a loan to a guest. NULL for other loans and once the guest is deleted.';
COMMENT ON COLUMN ember_schema.lending_request.borrower_name IS
    'The name of the member or guest who borrows, copied when the loan was made and kept for its history. Replaced by a placeholder when the member is deleted. NULL for a loan to a station.';
COMMENT ON COLUMN ember_schema.lending_request.estimate_cents IS
    'The non-binding price of the whole loan in cents, worked out from the prices of its lines when it was made. NULL where no price applies.';

ALTER TABLE ember_schema.lending_request_item
    ADD COLUMN price_cents INTEGER NULL,
    ADD COLUMN price_unit  TEXT    NULL,
    ADD COLUMN price_note  TEXT    NULL,
    ADD CONSTRAINT lending_request_item_price CHECK (price_cents IS NULL OR price_cents >= 0),
    ADD CONSTRAINT lending_request_item_unit CHECK (price_unit IN ('PER_RENTAL', 'PER_DAY', 'PER_WEEKEND')),
    ADD CONSTRAINT lending_request_item_priced CHECK ((price_cents IS NULL) = (price_unit IS NULL));

COMMENT ON COLUMN ember_schema.lending_request_item.price_cents IS
    'The price of the line in cents, copied from the terms when the loan was made, so a later change of the terms leaves it alone. NULL for no price.';
COMMENT ON COLUMN ember_schema.lending_request_item.price_unit IS
    'What the price is for: PER_RENTAL, PER_DAY or PER_WEEKEND. NULL exactly when there is no price.';
COMMENT ON COLUMN ember_schema.lending_request_item.price_note IS
    'The note shown with the price, copied with it, or NULL.';

ALTER TABLE ember_schema.lending_message
    ALTER COLUMN sender_station_uid DROP NOT NULL,
    ADD COLUMN sender_kind TEXT NOT NULL DEFAULT 'STATION',
    ADD CONSTRAINT lending_message_sender_kind CHECK (sender_kind IN ('STATION', 'MEMBER', 'GUEST')),
    ADD CONSTRAINT lending_message_sender CHECK ((sender_kind = 'STATION') = (sender_station_uid IS NOT NULL));

COMMENT ON COLUMN ember_schema.lending_message.sender_station_uid IS
    'The station that wrote the message, by its uid, for a message of a station. NULL for a message of a borrowing member or guest.';
COMMENT ON COLUMN ember_schema.lending_message.sender_kind IS
    'Who wrote the message: STATION (one of the stations of the loan), MEMBER (the borrowing member) or GUEST (the borrowing guest).';

-- Lending: pieces on loan to a member or a guest

ALTER TABLE ember_schema.inventory_item
    ADD COLUMN custody_loan_id INTEGER NULL REFERENCES ember_schema.lending_request (id) ON DELETE SET NULL,
    DROP CONSTRAINT chk_inventory_item_custody;

ALTER TABLE ember_schema.inventory_item
    ADD CONSTRAINT chk_inventory_item_custody CHECK (
        CASE custody
            WHEN 'WITH_OWNER' THEN custody_station_id IS NULL AND custody_movement_id IS NULL
                AND assigned_to IS NULL AND lost_at IS NULL
            WHEN 'AT_STATION' THEN custody_movement_id IS NULL
                AND assigned_to IS NULL AND lost_at IS NULL
            WHEN 'WITH_MEMBER' THEN custody_movement_id IS NULL
                AND lost_at IS NULL
            WHEN 'WITH_PARTNER' THEN custody_movement_id IS NULL
                AND assigned_to IS NULL AND lost_at IS NULL
            WHEN 'ON_LOAN' THEN assigned_to IS NULL AND custody_movement_id IS NULL AND lost_at IS NULL
            WHEN 'IN_TRANSIT' THEN assigned_to IS NULL AND lost_at IS NULL
            WHEN 'LOST' THEN custody_movement_id IS NULL AND lost_at IS NOT NULL
            ELSE FALSE
            END
        ),
    ADD CONSTRAINT chk_inventory_item_custody_loan
        CHECK (custody = 'ON_LOAN' OR custody_loan_id IS NULL);

CREATE INDEX idx_inventory_item_custody_loan
    ON ember_schema.inventory_item (custody_loan_id)
    WHERE custody_loan_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.inventory_item.custody
    IS 'Who has the item right now: WITH_OWNER in the owner''s own store, AT_STATION held by a station that does not own it, WITH_MEMBER held by a member, WITH_PARTNER lent to a federation partner, ON_LOAN lent to a member or a guest of the station, IN_TRANSIT between two parties, LOST missing and still on the record of whoever had it.';
COMMENT ON COLUMN ember_schema.inventory_item.custody_loan_id
    IS 'The loan to a member or a guest holding the item while it is ON_LOAN, null for every other custody. Null while it stands only when that loan has since been removed.';

-- Lending: documents shown publicly. A document of a kind or a piece may be shown to members and the public in the
-- catalog; borrowers read the open documents of their loan while it runs, without this flag.

ALTER TABLE ember_schema.inventory_attachment
    ADD COLUMN shared_publicly BOOLEAN NOT NULL DEFAULT FALSE,
    ADD CONSTRAINT inventory_attachment_internal_stays_private CHECK (NOT (internal AND shared_publicly));

COMMENT ON COLUMN ember_schema.inventory_attachment.shared_publicly IS
    'Whether members and the public see the document in the lending catalog, on a kind or piece offered to them. Never on an internal document.';

-- Lending: blocks of an appointment

ALTER TABLE ember_schema.inventory_block
    ADD COLUMN event_id   INTEGER NULL REFERENCES ember_schema.station_event (id) ON DELETE CASCADE,
    ADD COLUMN event_date DATE    NULL,
    ADD COLUMN need_id    INTEGER NULL REFERENCES ember_schema.event_equipment_need (id) ON DELETE SET NULL,
    ADD CONSTRAINT inventory_block_event_date CHECK (event_date IS NULL OR event_id IS NOT NULL),
    ADD CONSTRAINT inventory_block_need CHECK (need_id IS NULL OR event_id IS NOT NULL);

CREATE INDEX idx_inventory_block_event
    ON ember_schema.inventory_block (event_id, event_date)
    WHERE event_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.inventory_block.event_id IS
    'References the appointment of the station the gear is reserved for, or NULL for a block set by hand. The block goes when the appointment is cancelled or deleted.';

CREATE INDEX idx_inventory_block_need
    ON ember_schema.inventory_block (need_id)
    WHERE need_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.inventory_block.need_id IS
    'References the line of the appointment''s equipment the reservation answers, which counts it as covering that line even where it sets aside a substitute. NULL for a block set by hand, a reservation picked without a line, or once the line is deleted; the reservation then stays for the appointment.';
COMMENT ON COLUMN ember_schema.inventory_block.event_date IS
    'The date of the appointment the gear is reserved for, for one date of a series, or NULL for the appointment as a whole.';

-- Lending: members
-- A member collects what they want to borrow from their own station in a list of their own, beside the one list
-- the station keeps for its partners. Every list gets an id of its own, and its lines name the list rather than the
-- station.

ALTER TABLE ember_schema.lending_cart
    ADD COLUMN id        SERIAL,
    ADD COLUMN member_id INTEGER NULL REFERENCES ember_schema.station_member (id) ON DELETE CASCADE;

ALTER TABLE ember_schema.lending_cart_line
    ADD COLUMN cart_id INTEGER NULL;

UPDATE ember_schema.lending_cart_line line
SET cart_id = cart.id
FROM ember_schema.lending_cart cart
WHERE cart.station_id = line.station_id
  AND cart.member_id IS NULL;

ALTER TABLE ember_schema.lending_cart_line
    DROP COLUMN station_id;

ALTER TABLE ember_schema.lending_cart
    DROP CONSTRAINT lending_cart_pkey,
    ADD PRIMARY KEY (id);

CREATE UNIQUE INDEX uq_lending_cart_station
    ON ember_schema.lending_cart (station_id)
    WHERE member_id IS NULL;

CREATE UNIQUE INDEX uq_lending_cart_member
    ON ember_schema.lending_cart (station_id, member_id)
    WHERE member_id IS NOT NULL;

ALTER TABLE ember_schema.lending_cart_line
    ALTER COLUMN cart_id SET NOT NULL,
    ADD CONSTRAINT lending_cart_line_cart_id_fkey FOREIGN KEY (cart_id)
        REFERENCES ember_schema.lending_cart (id) ON DELETE CASCADE,
    ADD CONSTRAINT lending_cart_line_unique
        UNIQUE NULLS NOT DISTINCT (cart_id, lending_station_uid, inventory_id, art_id, item_id, set_id);

COMMENT ON TABLE ember_schema.lending_cart IS
    'A list of gear somebody wants to borrow. A station keeps one for what it asks of its partner stations, which every member who may ask for gear works on; each member keeps one of their own for what they borrow from their station. Sending a list opens the requests and empties it.';
COMMENT ON COLUMN ember_schema.lending_cart.id IS 'Identifies the list.';
COMMENT ON COLUMN ember_schema.lending_cart.station_id IS
    'References the station the list belongs to: the borrowing station for its list of partner gear, the member''s own station for a member''s list.';
COMMENT ON COLUMN ember_schema.lending_cart.member_id IS
    'References the member whose own list it is, NULL for the station''s list of partner gear. The list goes with the member.';
COMMENT ON TABLE ember_schema.lending_cart_line IS
    'One thing in a list: a count of an inventory or of one of its kinds, a whole set, or one single piece. The ids are the lending station''s own and are not references here, since that station may run on another instance; on a member''s list it is the member''s own station.';
COMMENT ON COLUMN ember_schema.lending_cart_line.cart_id IS 'References the list the line belongs to.';
COMMENT ON COLUMN ember_schema.lending_cart_line.lending_station_uid IS
    'The identity of the station the gear is borrowed from: a partner station, or on a member''s list the member''s own station.';

INSERT INTO ember_schema.station_permission (name)
VALUES ('INVENTORY_LENDING_MEMBER')
ON CONFLICT (name) DO NOTHING;

-- Lending: members, overdue
-- A member's loan past its last day is announced once, to the member and to the station's lending managers. The
-- return reminders a station sends its partners keep their own mark.

ALTER TABLE ember_schema.lending_request
    ADD COLUMN overdue_notified_at TIMESTAMPTZ NULL;

COMMENT ON COLUMN ember_schema.lending_request.overdue_notified_at IS
    'When the member borrowing the gear and the station''s lending managers were notified that it is out past its last day, NULL while they were not. Only loans to members are notified, once, the day after the last day.';

-- Lending: guests. Somebody outside the station borrows as a guest: a name and a mail address, never a member. A
-- request a guest sends waits as a pending row until the guest confirms it; only then is it a loan.

CREATE TABLE ember_schema.lending_guest
(
    id                SERIAL PRIMARY KEY,
    station_id        INTEGER   NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    name              TEXT      NOT NULL,
    mail              TEXT      NOT NULL,
    phone             TEXT      NULL,
    mail_confirmed_at TIMESTAMP NULL,
    answers           JSONB     NOT NULL DEFAULT '[]'::JSONB,
    created_at        TIMESTAMP NOT NULL DEFAULT now(),
    last_used_at      TIMESTAMP NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_lending_guest_mail ON ember_schema.lending_guest (station_id, lower(mail));

COMMENT ON TABLE ember_schema.lending_guest IS
    'Somebody outside the station who borrows from it: one row per station and mail address. Never a member. Deleted with their answers a while after their last loan ended.';
COMMENT ON COLUMN ember_schema.lending_guest.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.lending_guest.station_id IS 'References the station the guest borrows from.';
COMMENT ON COLUMN ember_schema.lending_guest.name IS 'The name the guest gave, updated when they ask again.';
COMMENT ON COLUMN ember_schema.lending_guest.mail IS 'The mail address the guest is written to, unique per station regardless of case.';
COMMENT ON COLUMN ember_schema.lending_guest.phone IS 'A phone number the guest gave, or NULL.';
COMMENT ON COLUMN ember_schema.lending_guest.mail_confirmed_at IS 'When the guest confirmed the mail address, or when the management entered them; NULL before.';
COMMENT ON COLUMN ember_schema.lending_guest.answers IS 'The answers to the station''s extra questions for guests, by question, as JSON.';
COMMENT ON COLUMN ember_schema.lending_guest.created_at IS 'When the guest first borrowed or asked.';
COMMENT ON COLUMN ember_schema.lending_guest.last_used_at IS 'When the guest last borrowed or asked.';

ALTER TABLE ember_schema.lending_request
    ADD CONSTRAINT lending_request_borrower_guest_id_fkey
        FOREIGN KEY (borrower_guest_id) REFERENCES ember_schema.lending_guest (id) ON DELETE SET NULL,
    ADD COLUMN guest_token_hash     TEXT      NULL,
    ADD COLUMN submitter_hash       TEXT      NULL,
    ADD COLUMN consent_at           TIMESTAMP NULL,
    ADD COLUMN consent_terms_hash   TEXT      NULL,
    ADD COLUMN consent_privacy_link TEXT      NULL;

CREATE UNIQUE INDEX uq_lending_request_guest_token ON ember_schema.lending_request (guest_token_hash)
    WHERE guest_token_hash IS NOT NULL;
CREATE INDEX idx_lending_request_borrower_guest ON ember_schema.lending_request (borrower_guest_id)
    WHERE borrower_guest_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.lending_request.guest_token_hash IS
    'The SHA-256 of the link a guest manages the loan with, or NULL. Emptied when the guest is deleted.';
COMMENT ON COLUMN ember_schema.lending_request.submitter_hash IS
    'The hashed network address a guest sent the request from, never the address itself; NULL otherwise.';
COMMENT ON COLUMN ember_schema.lending_request.consent_at IS 'When the guest agreed to the rental terms and the privacy notice, or NULL.';
COMMENT ON COLUMN ember_schema.lending_request.consent_terms_hash IS 'The SHA-256 of the rental terms the guest agreed to, or NULL.';
COMMENT ON COLUMN ember_schema.lending_request.consent_privacy_link IS 'The privacy notice the guest was shown, or NULL.';

CREATE TABLE ember_schema.lending_guest_pending
(
    id                   SERIAL PRIMARY KEY,
    station_id           INTEGER   NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    name                 TEXT      NOT NULL,
    mail                 TEXT      NOT NULL,
    phone                TEXT      NULL,
    answers              JSONB     NOT NULL DEFAULT '[]'::JSONB,
    lines                JSONB     NOT NULL,
    date_from            DATE      NOT NULL,
    date_to              DATE      NOT NULL,
    occasion             TEXT      NOT NULL DEFAULT '',
    estimate_cents       INTEGER   NULL,
    consent_at           TIMESTAMP NOT NULL,
    consent_terms_hash   TEXT      NULL,
    consent_privacy_link TEXT      NULL,
    submitter_hash       TEXT      NULL,
    token_hash           TEXT      NOT NULL UNIQUE,
    created_at           TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT lending_guest_pending_days CHECK (date_to >= date_from)
);

CREATE INDEX idx_lending_guest_pending_station ON ember_schema.lending_guest_pending (station_id, lower(mail));

COMMENT ON TABLE ember_schema.lending_guest_pending IS
    'A guest''s request waiting for the guest to confirm the mail address. It becomes the guest and a requested loan when confirmed, and is deleted after 48 hours otherwise.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.station_id IS 'References the station asked.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.name IS 'The name the guest gave.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.mail IS 'The mail address the confirmation link went to.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.phone IS 'A phone number the guest gave, or NULL.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.answers IS 'The answers to the station''s extra questions, as JSON.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.lines IS 'What is asked for, with the public prices copied when the request was sent, as JSON.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.date_from IS 'The first day asked for.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.date_to IS 'The last day asked for.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.occasion IS 'What the guest wants the gear for.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.estimate_cents IS 'The non-binding price shown to the guest, or NULL without prices.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.consent_at IS 'When the guest agreed to the rental terms and the privacy notice.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.consent_terms_hash IS 'The SHA-256 of the rental terms shown, or NULL.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.consent_privacy_link IS 'The privacy notice shown, or NULL.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.submitter_hash IS 'The hashed network address the request came from, never the address itself.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.token_hash IS 'The SHA-256 of the link mailed to the guest.';
COMMENT ON COLUMN ember_schema.lending_guest_pending.created_at IS 'When the request was sent.';

-- Lending: public rental settings and the questions guests answer. One row of settings per station.

CREATE TABLE ember_schema.lending_rental_settings
(
    station_id              INTEGER   NOT NULL PRIMARY KEY REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    enabled                 BOOLEAN   NOT NULL DEFAULT FALSE,
    terms_text              TEXT      NOT NULL DEFAULT '',
    privacy_link            TEXT      NULL,
    notice_days             INTEGER   NOT NULL DEFAULT 2,
    longest_days            INTEGER   NOT NULL DEFAULT 14,
    horizon_months          INTEGER   NOT NULL DEFAULT 12,
    default_max_per_request INTEGER   NOT NULL DEFAULT 10,
    notify_member_ids       INTEGER[] NOT NULL DEFAULT '{}',
    embed_origins           TEXT[]    NOT NULL DEFAULT '{}',
    guest_retention_days    INTEGER   NULL,
    updated_at              TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT lending_rental_settings_notice CHECK (notice_days BETWEEN 0 AND 365),
    CONSTRAINT lending_rental_settings_longest CHECK (longest_days BETWEEN 1 AND 365),
    CONSTRAINT lending_rental_settings_horizon CHECK (horizon_months BETWEEN 1 AND 36),
    CONSTRAINT lending_rental_settings_max CHECK (default_max_per_request >= 1),
    CONSTRAINT lending_rental_settings_retention CHECK (guest_retention_days IS NULL OR guest_retention_days >= 1)
);

COMMENT ON TABLE ember_schema.lending_rental_settings IS
    'How a station rents gear out to the public on its public pages. A station without a row rents nothing out.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.station_id IS 'References the station.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.enabled IS 'Whether the public rental is open; only a station that can send mail may open it.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.terms_text IS 'The rental terms a guest agrees to when asking.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.privacy_link IS 'The privacy notice shown to guests, or NULL for the instance''s.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.notice_days IS 'How many days before the first day a guest has to ask at least.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.longest_days IS 'How many days one rental may last at most.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.horizon_months IS 'How many months ahead guests may ask.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.default_max_per_request IS 'How many of one thing a request may ask for where the public terms set no maximum; also the highest count the public is ever shown.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.notify_member_ids IS 'The members told of new guest requests; empty for the lending managers.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.embed_origins IS 'The sites allowed to show the rental in a frame, as https origins.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.guest_retention_days IS 'How many days a guest is kept after their last loan ended, fewer than the instance keeps; NULL for the instance''s.';
COMMENT ON COLUMN ember_schema.lending_rental_settings.updated_at IS 'When the settings last changed.';

CREATE TABLE ember_schema.lending_rental_field
(
    id         SERIAL PRIMARY KEY,
    station_id INTEGER NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    name       TEXT    NOT NULL,
    field_type TEXT    NOT NULL,
    config     JSONB   NOT NULL DEFAULT '{}'::JSONB,
    position   INTEGER NOT NULL DEFAULT 0,
    required   BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_lending_rental_field_station ON ember_schema.lending_rental_field (station_id, position);

COMMENT ON TABLE ember_schema.lending_rental_field IS 'A question the station asks every guest who requests gear.';
COMMENT ON COLUMN ember_schema.lending_rental_field.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.lending_rental_field.station_id IS 'References the station asking.';
COMMENT ON COLUMN ember_schema.lending_rental_field.name IS 'The question as the guest reads it.';
COMMENT ON COLUMN ember_schema.lending_rental_field.field_type IS 'What kind of answer the question takes.';
COMMENT ON COLUMN ember_schema.lending_rental_field.config IS 'The options and the placeholder of the question, as JSON.';
COMMENT ON COLUMN ember_schema.lending_rental_field.position IS 'Where the question stands, lowest first.';
COMMENT ON COLUMN ember_schema.lending_rental_field.required IS 'Whether a guest has to answer the question.';

-- Lending: where the invoices of loans are booked

CREATE TABLE ember_schema.lending_invoicing
(
    station_id  INTEGER     NOT NULL PRIMARY KEY REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    account_id  INTEGER     NOT NULL REFERENCES ember_schema.finance_account (id) ON DELETE CASCADE,
    fund_id     INTEGER     NOT NULL REFERENCES ember_schema.finance_fund (id) ON DELETE CASCADE,
    category_id INTEGER     NOT NULL REFERENCES ember_schema.finance_category (id) ON DELETE CASCADE,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_lending_invoicing_account ON ember_schema.lending_invoicing (account_id);
CREATE INDEX idx_lending_invoicing_fund ON ember_schema.lending_invoicing (fund_id);
CREATE INDEX idx_lending_invoicing_category ON ember_schema.lending_invoicing (category_id);

COMMENT ON TABLE ember_schema.lending_invoicing IS
    'Where a station books the invoices of its loans to guests and members. No row means loans are not invoiced; removing the account, fund or category removes the row.';
COMMENT ON COLUMN ember_schema.lending_invoicing.station_id IS 'The station whose loans are invoiced.';
COMMENT ON COLUMN ember_schema.lending_invoicing.account_id IS 'The finance account the invoices are booked on.';
COMMENT ON COLUMN ember_schema.lending_invoicing.fund_id IS 'The fund of that account the invoices belong to; its holder issues them and decides whether VAT applies.';
COMMENT ON COLUMN ember_schema.lending_invoicing.category_id IS 'The income category the invoices are booked under.';
COMMENT ON COLUMN ember_schema.lending_invoicing.updated_at IS 'When the setting was last written.';

-- An outgoing invoice another feature issued through finance, such as the rental of gear, carries that feature's mark for the list of outgoing invoices.

CREATE TABLE ember_schema.finance_invoice_feature_link
(
    invoice_id INTEGER PRIMARY KEY REFERENCES ember_schema.finance_invoice (id) ON DELETE CASCADE,
    feature    TEXT NOT NULL,
    label      TEXT NOT NULL
);

COMMENT ON TABLE ember_schema.finance_invoice_feature_link IS
    'The feature an outgoing invoice was issued by, such as the rental of gear. The station''s own list of outgoing invoices shows the label with a link the feature provides; a partner station never sees it. Kept with its invoice.';
COMMENT ON COLUMN ember_schema.finance_invoice_feature_link.invoice_id IS 'References the outgoing invoice; the row goes with the invoice.';
COMMENT ON COLUMN ember_schema.finance_invoice_feature_link.feature IS 'The key of the feature that issued the invoice, which finds the page the invoice belongs to.';
COMMENT ON COLUMN ember_schema.finance_invoice_feature_link.label IS 'What the list of outgoing invoices shows beside the invoice, in the station''s language.';

-- Lending: rental agreements drawn from templates of their own kind and filed with the loan, bound to no member.

ALTER TABLE ember_schema.member_document
    DROP CONSTRAINT member_document_kind_check,
    ADD CONSTRAINT member_document_kind_check CHECK (kind IN ('GENERAL', 'INVOICE', 'RENTAL_AGREEMENT'));

COMMENT ON COLUMN ember_schema.member_document.kind IS
    'What the document is: GENERAL for the station''s paperwork, INVOICE for an invoice kept with the finances, RENTAL_AGREEMENT for the rental agreement of a loan kept with the loan. Everything but GENERAL is bound to no member, left out of every document list and opened only through the feature that filed it.';

ALTER TABLE ember_schema.document_template
    DROP CONSTRAINT document_template_finance_kind_check,
    ADD CONSTRAINT document_template_finance_kind_check
        CHECK (finance_kind IN ('INVOICE', 'DONATION_RECEIPT', 'COLLECTIVE_RECEIPT', 'RENTAL_AGREEMENT'));

DROP INDEX ember_schema.idx_document_template_finance_kind;

CREATE UNIQUE INDEX idx_document_template_finance_kind
    ON ember_schema.document_template (station_id, finance_kind)
    WHERE finance_kind IN ('INVOICE', 'DONATION_RECEIPT', 'COLLECTIVE_RECEIPT') AND archived_at IS NULL;

COMMENT ON COLUMN ember_schema.document_template.finance_kind IS
    'What kind of document about no member the template draws: INVOICE, DONATION_RECEIPT or COLLECTIVE_RECEIPT for an outgoing finance document, RENTAL_AGREEMENT for the rental agreement of a loan; NULL for a template of member documents. Such a template is never offered for members, self service or appointments. A station has at most one template in use per finance kind, which every document of that kind is drawn from, and a finance template carries no signatures; a station may keep any number of rental agreement templates, which may ask for signatures.';

ALTER TABLE ember_schema.document_generation
    ADD COLUMN subject_name TEXT NULL;

COMMENT ON COLUMN ember_schema.document_generation.subject_name IS
    'The name of whom a document about no member was drawn for, such as the guest a rental agreement is drawn for, as it was then; such a document is left out of the station''s generation log. NULL for a document about a member.';

CREATE TABLE ember_schema.lending_request_document
(
    id          SERIAL PRIMARY KEY,
    request_id  INTEGER     NOT NULL REFERENCES ember_schema.lending_request (id) ON DELETE CASCADE,
    document_id INTEGER     NOT NULL UNIQUE REFERENCES ember_schema.member_document (id) ON DELETE CASCADE,
    kind        TEXT        NOT NULL CHECK (kind IN ('RENTAL_AGREEMENT')),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_lending_request_document_request ON ember_schema.lending_request_document (request_id, created_at);

COMMENT ON TABLE ember_schema.lending_request_document IS
    'A document filed with a loan to a member or a guest, such as its rental agreement. The document is bound to no member and kept apart from every document list; the lending managers read it through the loan.';
COMMENT ON COLUMN ember_schema.lending_request_document.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.lending_request_document.request_id IS 'References the loan the document is filed with.';
COMMENT ON COLUMN ember_schema.lending_request_document.document_id IS 'References the document, of the kind the row holds.';
COMMENT ON COLUMN ember_schema.lending_request_document.kind IS 'What the document is for the loan: RENTAL_AGREEMENT.';
COMMENT ON COLUMN ember_schema.lending_request_document.created_at IS 'When the document was filed with the loan.';

-- Lending: charges and the billing address of a loan

CREATE TABLE ember_schema.lending_charge
(
    id               SERIAL PRIMARY KEY,
    request_id       INTEGER        NOT NULL REFERENCES ember_schema.lending_request (id) ON DELETE CASCADE,
    position         INTEGER        NOT NULL CHECK (position >= 1),
    text             TEXT           NOT NULL CHECK (length(text) BETWEEN 1 AND 200),
    quantity         NUMERIC(12, 3) NOT NULL CHECK (quantity > 0 AND quantity <= 1000000),
    unit             TEXT CHECK (length(unit) BETWEEN 1 AND 30),
    unit_price_cents BIGINT         NOT NULL CHECK (unit_price_cents BETWEEN 0 AND 99999999999),
    vat_rate         SMALLINT       NOT NULL CHECK (vat_rate IN (0, 7, 19)),
    UNIQUE (request_id, position)
);

COMMENT ON TABLE ember_schema.lending_charge IS
    'What a loan to a guest or a member charges, in the shape of the positions of an invoice, so the loan shows what its invoice will state. Seeded from the prices copied onto the lines when the loan is approved, then edited by the lending managers until an invoice is issued.';
COMMENT ON COLUMN ember_schema.lending_charge.request_id IS 'References the loan the charge belongs to.';
COMMENT ON COLUMN ember_schema.lending_charge.position IS 'Its place in the list, counted from 1.';
COMMENT ON COLUMN ember_schema.lending_charge.text IS 'What is charged, as the invoice prints it.';
COMMENT ON COLUMN ember_schema.lending_charge.quantity IS 'How many units are charged, above zero and with at most three decimals.';
COMMENT ON COLUMN ember_schema.lending_charge.unit IS 'What one unit is, such as Tag or Stück, or NULL for none.';
COMMENT ON COLUMN ember_schema.lending_charge.unit_price_cents IS 'The net price of one unit in euro cents.';
COMMENT ON COLUMN ember_schema.lending_charge.vat_rate IS 'The VAT rate in percent: 0, 7 or 19. Above 0 only where the holder issuing the invoices charges VAT.';

ALTER TABLE ember_schema.lending_request
    ADD COLUMN billing_address TEXT CHECK (length(billing_address) <= 500);

COMMENT ON COLUMN ember_schema.lending_request.billing_address IS
    'The address an invoice for a loan to a guest goes to, as the guest gave it or a lending manager completed it; NULL until known. An invoice is issued only with one.';

ALTER TABLE ember_schema.lending_guest_pending
    ADD COLUMN billing_address TEXT CHECK (length(billing_address) <= 500);

COMMENT ON COLUMN ember_schema.lending_guest_pending.billing_address IS
    'The billing address the guest gave, asked while the station invoices its loans; copied onto the loan on confirmation.';

-- Lending: the rental agreement a guest signs by link or in front of a witness, and the template the station draws it from.

ALTER TABLE ember_schema.document_template_field
    DROP CONSTRAINT document_template_field_role_check,
    ADD CONSTRAINT document_template_field_role_check
        CHECK (role IN ('PARTICIPANT', 'GUARDIAN_1', 'GUARDIAN_2', 'EACH_GUARDIAN', 'ANY_GUARDIAN', 'ISSUER', 'BORROWER'));

CREATE TABLE ember_schema.lending_agreement_settings
(
    station_id            INTEGER     NOT NULL PRIMARY KEY REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    template_id           INTEGER     NULL REFERENCES ember_schema.document_template (id) ON DELETE SET NULL,
    signed_before_handout BOOLEAN     NOT NULL DEFAULT TRUE,
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);

COMMENT ON TABLE ember_schema.lending_agreement_settings IS
    'Whether a station has its guests sign a rental agreement, one row per station that set it up.';
COMMENT ON COLUMN ember_schema.lending_agreement_settings.station_id IS 'References the station that lends.';
COMMENT ON COLUMN ember_schema.lending_agreement_settings.template_id IS
    'References the station''s rental agreement template every guest loan''s agreement is drawn from when the loan is approved. NULL draws none.';
COMMENT ON COLUMN ember_schema.lending_agreement_settings.signed_before_handout IS
    'Whether a guest loan is only handed out once its rental agreement is signed. Has no effect without a template.';
COMMENT ON COLUMN ember_schema.lending_agreement_settings.updated_at IS 'When the setting last changed.';

CREATE TABLE ember_schema.lending_agreement_signature
(
    id                SERIAL PRIMARY KEY,
    request_id        INTEGER     NOT NULL REFERENCES ember_schema.lending_request (id) ON DELETE CASCADE,
    document_id       INTEGER     NOT NULL UNIQUE REFERENCES ember_schema.member_document (id) ON DELETE CASCADE,
    way               TEXT        NOT NULL CHECK (way IN ('LINK', 'WITNESSED')),
    signed_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    signer_name       TEXT        NOT NULL,
    statement         TEXT        NOT NULL,
    picture           BYTEA       NOT NULL,
    mail              TEXT        NULL,
    submitter_hash    TEXT        NULL,
    witness_member_id INTEGER     NULL REFERENCES ember_schema.station_member (id) ON DELETE SET NULL,
    sealed_sha256     TEXT        NOT NULL CHECK (sealed_sha256 ~ '^[0-9a-f]{64}$'),
    CONSTRAINT lending_agreement_signature_link CHECK (way <> 'LINK' OR mail IS NOT NULL)
);

CREATE INDEX idx_lending_agreement_signature_request ON ember_schema.lending_agreement_signature (request_id);
CREATE INDEX idx_lending_agreement_signature_witness ON ember_schema.lending_agreement_signature (witness_member_id)
    WHERE witness_member_id IS NOT NULL;

COMMENT ON TABLE ember_schema.lending_agreement_signature IS
    'The borrower''s signature on the rental agreement of a guest loan: how and when it was given, what the borrower confirmed and the picture drawn. The agreement is sealed with the station''s key once signed; this row is the evidence beside it.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.request_id IS 'References the loan the agreement belongs to.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.document_id IS
    'References the agreement that was signed, a document of kind RENTAL_AGREEMENT whose current version is the sealed, signed one.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.way IS
    'How it was signed: LINK by the guest on the page the station mailed them, WITNESSED on site in front of a member.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.signed_at IS 'When the borrower signed.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.signer_name IS 'The name the borrower signed under, as they gave it.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.statement IS 'The statement the borrower confirmed with the signature.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.picture IS 'The signature as drawn, a cleaned PNG, which the sealed agreement shows in the borrower''s field.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.mail IS
    'The confirmed mail address the link was sent to, for a signature by link; NULL otherwise.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.submitter_hash IS
    'The hashed network address the signature came from, never the address itself: the guest''s for a signature by link, the witness''s device for a witnessed one; NULL where none could be read.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.witness_member_id IS
    'References the member in front of whom the borrower signed, for a witnessed signature; NULL otherwise and once that member was deleted.';
COMMENT ON COLUMN ember_schema.lending_agreement_signature.sealed_sha256 IS 'The SHA-256 of the sealed, signed agreement, lowercase hex.';

-- Lending: the invoices issued for loans

CREATE TABLE ember_schema.lending_invoice
(
    id                  SERIAL PRIMARY KEY,
    request_id          INTEGER     NOT NULL REFERENCES ember_schema.lending_request (id) ON DELETE CASCADE,
    finance_document_id INTEGER     NULL REFERENCES ember_schema.finance_document (id) ON DELETE SET NULL,
    invoice_id          INTEGER     NULL REFERENCES ember_schema.finance_invoice (id) ON DELETE SET NULL,
    reference           TEXT        NOT NULL,
    issued_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_lending_invoice_request ON ember_schema.lending_invoice (request_id, issued_at);
CREATE INDEX idx_lending_invoice_invoice ON ember_schema.lending_invoice (invoice_id);
CREATE INDEX idx_lending_invoice_document ON ember_schema.lending_invoice (finance_document_id);

COMMENT ON TABLE ember_schema.lending_invoice IS
    'The invoices issued through the finances for a loan to a guest or a member, one row per issued invoice. The current one is the last that is not cancelled; whether it is paid is read from the finances, never kept here.';
COMMENT ON COLUMN ember_schema.lending_invoice.request_id IS 'References the loan the invoice was issued for.';
COMMENT ON COLUMN ember_schema.lending_invoice.finance_document_id IS 'References the issued finance document, NULL once the finances deleted it after its retention.';
COMMENT ON COLUMN ember_schema.lending_invoice.invoice_id IS 'References the outgoing invoice, NULL once the finances deleted it after its retention.';
COMMENT ON COLUMN ember_schema.lending_invoice.reference IS 'The invoice number, copied so the loan names its invoice after the finances deleted it.';
COMMENT ON COLUMN ember_schema.lending_invoice.issued_at IS 'When the invoice was issued.';

-- Lending: an offer and a loan line carry a price per day, per weekend (Friday to Monday), per week and per rental, each optional. The single price of each row is carried over to the column of its unit.

ALTER TABLE ember_schema.lending_terms
    ADD COLUMN price_day_cents     INTEGER NULL CHECK (price_day_cents >= 0),
    ADD COLUMN price_weekend_cents INTEGER NULL CHECK (price_weekend_cents >= 0),
    ADD COLUMN price_week_cents    INTEGER NULL CHECK (price_week_cents >= 0),
    ADD COLUMN price_rental_cents  INTEGER NULL CHECK (price_rental_cents >= 0);

UPDATE ember_schema.lending_terms
SET price_day_cents     = CASE WHEN price_unit = 'PER_DAY' THEN price_cents END,
    price_weekend_cents = CASE WHEN price_unit = 'PER_WEEKEND' THEN price_cents END,
    price_rental_cents  = CASE WHEN price_unit = 'PER_RENTAL' THEN price_cents END
WHERE price_cents IS NOT NULL;

ALTER TABLE ember_schema.lending_terms
    DROP CONSTRAINT lending_terms_price,
    DROP CONSTRAINT lending_terms_unit,
    DROP CONSTRAINT lending_terms_priced,
    DROP COLUMN price_cents,
    DROP COLUMN price_unit;

COMMENT ON COLUMN ember_schema.lending_terms.price_day_cents IS 'The price of one day in cents, or NULL for none.';
COMMENT ON COLUMN ember_schema.lending_terms.price_weekend_cents IS 'The price of one weekend, Friday to Monday, in cents, or NULL for none.';
COMMENT ON COLUMN ember_schema.lending_terms.price_week_cents IS 'The price of one week, any seven days in a row, a week begun counting in full, in cents, or NULL for none.';
COMMENT ON COLUMN ember_schema.lending_terms.price_rental_cents IS 'The flat price of a whole loan in cents, taken where it is cheaper than the days, weekends and weeks, or NULL for none.';
COMMENT ON COLUMN ember_schema.lending_terms.price_note IS 'A note shown with the prices, such as a deposit to bring, or NULL.';

ALTER TABLE ember_schema.lending_request_item
    ADD COLUMN price_day_cents     INTEGER NULL CHECK (price_day_cents >= 0),
    ADD COLUMN price_weekend_cents INTEGER NULL CHECK (price_weekend_cents >= 0),
    ADD COLUMN price_week_cents    INTEGER NULL CHECK (price_week_cents >= 0),
    ADD COLUMN price_rental_cents  INTEGER NULL CHECK (price_rental_cents >= 0);

UPDATE ember_schema.lending_request_item
SET price_day_cents     = CASE WHEN price_unit = 'PER_DAY' THEN price_cents END,
    price_weekend_cents = CASE WHEN price_unit = 'PER_WEEKEND' THEN price_cents END,
    price_rental_cents  = CASE WHEN price_unit = 'PER_RENTAL' THEN price_cents END
WHERE price_cents IS NOT NULL;

ALTER TABLE ember_schema.lending_request_item
    DROP CONSTRAINT lending_request_item_price,
    DROP CONSTRAINT lending_request_item_unit,
    DROP CONSTRAINT lending_request_item_priced,
    DROP COLUMN price_cents,
    DROP COLUMN price_unit;

COMMENT ON COLUMN ember_schema.lending_request_item.price_day_cents IS 'The price of one day in cents, copied from the terms when the loan was made, or NULL for none.';
COMMENT ON COLUMN ember_schema.lending_request_item.price_weekend_cents IS 'The price of one weekend, Friday to Monday, in cents, copied from the terms when the loan was made, or NULL for none.';
COMMENT ON COLUMN ember_schema.lending_request_item.price_week_cents IS 'The price of one week in cents, copied from the terms when the loan was made, or NULL for none.';
COMMENT ON COLUMN ember_schema.lending_request_item.price_rental_cents IS 'The flat price of the whole loan in cents, copied from the terms when the loan was made, or NULL for none.';
COMMENT ON COLUMN ember_schema.lending_request_item.price_note IS 'The note shown with the prices, copied with them, or NULL.';

UPDATE ember_schema.lending_guest_pending pending
SET lines = (SELECT jsonb_agg(
                        CASE
                            WHEN jsonb_typeof(line -> 'price') = 'object' THEN jsonb_set(
                                    line,
                                    '{price}',
                                    jsonb_strip_nulls(jsonb_build_object(
                                            'dayCents', CASE WHEN line #>> '{price,unit}' = 'PER_DAY' THEN line #> '{price,cents}' END,
                                            'weekendCents', CASE WHEN line #>> '{price,unit}' = 'PER_WEEKEND' THEN line #> '{price,cents}' END,
                                            'rentalCents', CASE WHEN line #>> '{price,unit}' = 'PER_RENTAL' THEN line #> '{price,cents}' END,
                                            'note', line #> '{price,note}')))
                            ELSE line
                            END ORDER BY position)
             FROM jsonb_array_elements(pending.lines) WITH ORDINALITY AS each(line, position))
WHERE jsonb_typeof(pending.lines) = 'array'
  AND jsonb_array_length(pending.lines) > 0;

-- Lending: the longest a loan of a station may last, for members, guests and partner organisations alike, with an optional shorter or longer bound per offer. The public rental's longest period becomes the station's.

CREATE TABLE ember_schema.lending_settings
(
    station_id   INTEGER   NOT NULL PRIMARY KEY REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    longest_days INTEGER   NOT NULL DEFAULT 14,
    updated_at   TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT lending_settings_longest CHECK (longest_days BETWEEN 1 AND 365)
);

COMMENT ON TABLE ember_schema.lending_settings IS
    'How a station lends in general, whoever borrows. A station without a row lends by the defaults.';
COMMENT ON COLUMN ember_schema.lending_settings.station_id IS 'References the station.';
COMMENT ON COLUMN ember_schema.lending_settings.longest_days IS 'How many days one loan of the station may last at most, unless an offer sets its own bound.';
COMMENT ON COLUMN ember_schema.lending_settings.updated_at IS 'When the settings last changed.';

INSERT INTO ember_schema.lending_settings(station_id, longest_days)
SELECT station_id, longest_days
FROM ember_schema.lending_rental_settings;

ALTER TABLE ember_schema.lending_rental_settings
    DROP CONSTRAINT lending_rental_settings_longest,
    DROP COLUMN longest_days;

ALTER TABLE ember_schema.lending_terms
    ADD COLUMN longest_days INTEGER NULL,
    ADD CONSTRAINT lending_terms_longest CHECK (longest_days IS NULL OR longest_days BETWEEN 1 AND 365);

COMMENT ON COLUMN ember_schema.lending_terms.longest_days IS
    'How many days one loan of this gear may last at most for this audience, replacing the station''s bound, or NULL for the station''s.';

-- Lending: a deposit per piece at the level of the members and of the public, capped per request by the station, and what became of the deposit of a loan.

ALTER TABLE ember_schema.lending_terms
    ADD COLUMN deposit_cents INTEGER NULL,
    ADD CONSTRAINT lending_terms_deposit CHECK (deposit_cents IS NULL OR deposit_cents >= 0);

COMMENT ON COLUMN ember_schema.lending_terms.deposit_cents IS
    'The deposit one piece of this gear asks of this audience, in cents, or NULL for none.';

ALTER TABLE ember_schema.lending_settings
    ADD COLUMN member_deposit_cap_cents INTEGER NULL,
    ADD CONSTRAINT lending_settings_member_deposit_cap CHECK (member_deposit_cap_cents IS NULL OR member_deposit_cap_cents >= 0);

COMMENT ON COLUMN ember_schema.lending_settings.member_deposit_cap_cents IS
    'The most deposit one loan to a member asks, in cents, or NULL for no cap.';

ALTER TABLE ember_schema.lending_rental_settings
    ADD COLUMN deposit_cap_cents INTEGER NULL,
    ADD CONSTRAINT lending_rental_settings_deposit_cap CHECK (deposit_cap_cents IS NULL OR deposit_cap_cents >= 0);

COMMENT ON COLUMN ember_schema.lending_rental_settings.deposit_cap_cents IS
    'The most deposit one loan to a guest asks, in cents, or NULL for no cap.';

ALTER TABLE ember_schema.lending_request
    ADD COLUMN deposit_cents          INTEGER   NULL,
    ADD COLUMN deposit_received_at    TIMESTAMP NULL,
    ADD COLUMN deposit_returned_cents INTEGER   NULL,
    ADD COLUMN deposit_kept_cents     INTEGER   NULL,
    ADD COLUMN deposit_note           TEXT      NULL,
    ADD CONSTRAINT lending_request_deposit CHECK (deposit_cents IS NULL OR deposit_cents >= 0),
    ADD CONSTRAINT lending_request_deposit_settled CHECK (
        (deposit_returned_cents IS NULL OR deposit_returned_cents >= 0)
            AND (deposit_kept_cents IS NULL OR deposit_kept_cents >= 0));

COMMENT ON COLUMN ember_schema.lending_request.deposit_cents IS
    'The deposit the loan asks, in cents, fixed when it was asked for, or NULL for none.';
COMMENT ON COLUMN ember_schema.lending_request.deposit_received_at IS
    'When the lender took the deposit in at the handout, or NULL while it was not taken.';
COMMENT ON COLUMN ember_schema.lending_request.deposit_returned_cents IS
    'How much of the deposit went back to the borrower at the return, in cents, or NULL before the return.';
COMMENT ON COLUMN ember_schema.lending_request.deposit_kept_cents IS
    'How much of the deposit the lender kept at the return, in cents, or NULL before the return.';
COMMENT ON COLUMN ember_schema.lending_request.deposit_note IS
    'Why part of the deposit was kept, or NULL.';
