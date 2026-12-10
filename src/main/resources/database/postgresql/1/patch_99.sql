-- The message stream stays open as long as a tab does, so its recorded durations are no response times. They are
-- removed from the request statistics, which no longer record the stream.

DELETE FROM ember_schema.api_request_log WHERE path LIKE '%/messages/events';

-- A caregiver key bills a fixed number of caregivers for the first group of children and one more per started group
-- beyond it. Saved keys keep one for the first group, which bills them as before.

ALTER TABLE ember_schema.attendance_report_preset
    ADD COLUMN first_group_caregivers INTEGER NOT NULL DEFAULT 1 CHECK (first_group_caregivers >= 1);

COMMENT ON COLUMN ember_schema.attendance_report_preset.first_group_caregivers IS
    'How many caregivers are billable for the first group of children under the saved caregiver key, at least one. Every further started group bills one more.';

-- A sheet can bill every caregiver present with all their hours, whatever the number of children, for sessions the
-- caregiver key does not fit. Every existing sheet keeps billing by the key.

ALTER TABLE ember_schema.attendance_session
    ADD COLUMN bill_all_caregivers BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN ember_schema.attendance_session.bill_all_caregivers IS
    'Whether a report billed with a caregiver key counts every caregiver present at this sheet with all their hours, whatever the number of children, instead of by the key.';
