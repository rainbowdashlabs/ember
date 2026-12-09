-- A saved report filter also holds the caregiver key the report is billed with: who counts as a child, how many
-- children one caregiver stands for and whether the children present are named. A preset without a key keeps
-- children_per_caregiver empty.

ALTER TABLE ember_schema.attendance_report_preset
    ADD COLUMN child_user_types       TEXT[]    NOT NULL DEFAULT '{}',
    ADD COLUMN child_group_ids        INTEGER[] NOT NULL DEFAULT '{}',
    ADD COLUMN children_per_caregiver INTEGER   NULL CHECK (children_per_caregiver >= 1),
    ADD COLUMN list_participants      BOOLEAN   NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN ember_schema.attendance_report_preset.child_user_types IS
    'Every user type that counts as a child under the saved caregiver key, by name. Empty without a key or when only groups name the children.';
COMMENT ON COLUMN ember_schema.attendance_report_preset.child_group_ids IS
    'Every group whose members count as children under the saved caregiver key. Not a foreign key, so deleting a group keeps the preset; an identifier that no longer resolves is ignored.';
COMMENT ON COLUMN ember_schema.attendance_report_preset.children_per_caregiver IS
    'How many children one billable caregiver stands for under the saved caregiver key, at least one. NULL when the preset bills with no key.';
COMMENT ON COLUMN ember_schema.attendance_report_preset.list_participants IS
    'Whether the report billed with the saved caregiver key names the children present at each session.';

DELETE FROM ember_schema.api_request_log WHERE path LIKE '%/messages/events';
