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

-- A check field and a check box of an uploaded form can compare their filled text with a value, so three boxes
-- bound to the same answer tick exactly one of them.

ALTER TABLE ember_schema.document_template_field
    ADD COLUMN IF NOT EXISTS check_equals TEXT NULL;

ALTER TABLE ember_schema.document_template_form_binding
    ADD COLUMN IF NOT EXISTS check_equals TEXT NULL;

COMMENT ON COLUMN ember_schema.document_template_field.check_equals IS
    'For a check field: the value its filled text has to match, ignoring case and surrounding blanks, for the cross to print. NULL prints the cross on any text that means yes.';
COMMENT ON COLUMN ember_schema.document_template_form_binding.check_equals IS
    'For a check box: the value the filled text has to match, ignoring case and surrounding blanks, for the box to be ticked. NULL ticks it on any text that means yes.';
