-- Breaks can come from a calendar somebody else publishes, such as the school holidays of a state. It is fetched once a day, and its entries are kept as breaks of the station.

CREATE TABLE ember_schema.station_break_calendar
(
    id              SERIAL PRIMARY KEY,
    station_id      INT         NOT NULL REFERENCES ember_schema.station (id) ON DELETE CASCADE,
    name            TEXT        NOT NULL,
    address         TEXT        NOT NULL,
    last_attempt_at TIMESTAMPTZ,
    last_success_at TIMESTAMPTZ,
    failure         TEXT CHECK (failure IN ('ADDRESS_REFUSED', 'UNREACHABLE', 'UNREADABLE', 'TOO_LARGE', 'EMPTY')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT station_break_calendar_address UNIQUE (station_id, address)
);

COMMENT ON TABLE ember_schema.station_break_calendar IS 'Calendars published elsewhere whose all-day entries a station takes over as breaks, fetched once a day.';
COMMENT ON COLUMN ember_schema.station_break_calendar.id IS 'Auto-generated primary key.';
COMMENT ON COLUMN ember_schema.station_break_calendar.station_id IS 'The station that takes the breaks over.';
COMMENT ON COLUMN ember_schema.station_break_calendar.name IS 'What the station calls the calendar.';
COMMENT ON COLUMN ember_schema.station_break_calendar.address IS 'The HTTPS address of the calendar. It can hold a private token of the publisher, so it is shown only to whoever edits breaks and never logged.';
COMMENT ON COLUMN ember_schema.station_break_calendar.last_attempt_at IS 'When the calendar was last asked for, whatever came of it.';
COMMENT ON COLUMN ember_schema.station_break_calendar.last_success_at IS 'When its entries were last taken over.';
COMMENT ON COLUMN ember_schema.station_break_calendar.failure IS 'Why the last attempt failed, NULL after a success.';
COMMENT ON COLUMN ember_schema.station_break_calendar.created_at IS 'When the station added the calendar.';

ALTER TABLE ember_schema.station_event_break
    ADD COLUMN calendar_id  INT REFERENCES ember_schema.station_break_calendar (id) ON DELETE SET NULL,
    ADD COLUMN external_uid TEXT,
    ADD COLUMN hidden       BOOLEAN NOT NULL DEFAULT FALSE;

CREATE UNIQUE INDEX idx_station_event_break_calendar_entry
    ON ember_schema.station_event_break (calendar_id, external_uid) WHERE calendar_id IS NOT NULL;

COMMENT ON COLUMN ember_schema.station_event_break.calendar_id IS 'The calendar the break comes from and is kept in step with, NULL for a break the station wrote itself.';
COMMENT ON COLUMN ember_schema.station_event_break.external_uid IS 'What the calendar recognises the entry by.';
COMMENT ON COLUMN ember_schema.station_event_break.hidden IS 'Whether the station set a break of a calendar aside: it no longer suspends anything, and the calendar does not bring it back.';
