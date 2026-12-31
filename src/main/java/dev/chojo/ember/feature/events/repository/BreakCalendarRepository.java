/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.repository;

import dev.chojo.ember.feature.events.entity.BreakCalendar;
import dev.chojo.ember.feature.events.entity.BreakCalendarFailure;
import dev.chojo.ember.feature.events.entity.CalendarBreak;
import dev.chojo.ember.feature.events.entity.EventBreak;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * The calendars stations take breaks over from, and the breaks that came from them.
 */
@Singleton
public class BreakCalendarRepository {
    private static final String COLUMNS = "id, station_id, name, address, last_success_at, failure";

    /** The calendars of a station, in the order they were added. */
    public List<BreakCalendar> findByStation(int stationId) {
        return query("SELECT %s FROM station_break_calendar WHERE station_id = :station_id ORDER BY id;", COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(BreakCalendar.map())
                .all();
    }

    /** One calendar. */
    public Optional<BreakCalendar> findById(int id) {
        return SqlSupport.findById("station_break_calendar", COLUMNS, id, BreakCalendar.map());
    }

    /**
     * Holds a calendar until the running transaction ends, so taking its breaks over and removing it wait for
     * each other.
     *
     * @param id the calendar
     * @return whether it is still there
     */
    public boolean lock(int id) {
        return SqlSupport.exists(
                "SELECT 1 FROM station_break_calendar WHERE id = :id FOR UPDATE;", call().bind("id", id));
    }

    /** Lets only one calendar at a time be added to a station, until the running transaction ends. */
    public void lockStation(int stationId) {
        SqlSupport.exists("SELECT 1 FROM station WHERE id = :id FOR NO KEY UPDATE;", call().bind("id", stationId));
    }

    /**
     * The calendars nobody asked for since a moment, the longest waiting first.
     *
     * <p>One that was never asked for arrived with a station that moved here, and the breaks it already has
     * follow a little later. It is left alone for a while, so they are not fetched ahead of them. Nobody reads
     * the breaks of a station that moved away or switched its appointments off, so theirs are not due.
     *
     * @param before       the moment
     * @param arrivedSince calendars that arrived after this moment and were never asked for are left out
     * @return the calendars that are due
     */
    public List<BreakCalendar> findDue(Instant before, Instant arrivedSince) {
        return query("""
                SELECT %s
                FROM station_break_calendar
                WHERE (last_attempt_at < :before OR (last_attempt_at IS NULL AND created_at < :arrived_since))
                  AND NOT EXISTS (SELECT 1
                                  FROM station
                                  WHERE station.id = station_break_calendar.station_id
                                    AND station.moved_away_at IS NOT NULL)
                  AND NOT EXISTS (SELECT 1
                                  FROM station_disabled_module disabled
                                  WHERE disabled.station_id = station_break_calendar.station_id
                                    AND disabled.module = 'EVENTS')
                ORDER BY last_attempt_at NULLS FIRST, id;""", COLUMNS)
                .single(call().bind("before", before, INSTANT_TIMESTAMP)
                        .bind("arrived_since", arrivedSince, INSTANT_TIMESTAMP))
                .map(BreakCalendar.map())
                .all();
    }

    /** Adds a calendar whose entries have not been taken over yet. */
    public BreakCalendar create(int stationId, String name, String address) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO station_break_calendar(station_id, name, address)
                VALUES (:station_id, :name, :address)
                RETURNING %s;""",
                call().bind("station_id", stationId).bind("name", name).bind("address", address),
                BreakCalendar.map(),
                COLUMNS);
    }

    /** Records that the entries of a calendar were taken over. */
    public void recordSuccess(int id, Instant at) {
        query("""
                UPDATE station_break_calendar
                SET last_attempt_at = :at, last_success_at = :at, failure = NULL
                WHERE id = :id;""")
                .single(call().bind("id", id).bind("at", at, INSTANT_TIMESTAMP))
                .update();
    }

    /** Records why a calendar could not be taken over, leaving when that last worked. */
    public void recordFailure(int id, Instant at, BreakCalendarFailure failure) {
        query("""
                UPDATE station_break_calendar
                SET last_attempt_at = :at, failure = :failure
                WHERE id = :id;""")
                .single(call().bind("id", id).bind("at", at, INSTANT_TIMESTAMP).bind("failure", failure))
                .update();
    }

    /** Removes a calendar. Breaks still pointing at it stay as breaks of the station. */
    public void delete(BreakCalendar calendar) {
        SqlSupport.deleteByIdInStation("station_break_calendar", calendar.id(), calendar.stationId());
    }

    /**
     * Turns a break the station wrote itself into the calendar's, where it has the same name and days as an
     * entry the calendar has not brought yet. So holidays entered before do not stand there twice.
     *
     * @return whether there was such a break
     */
    public boolean adopt(BreakCalendar calendar, CalendarBreak entry) {
        return query("""
                UPDATE station_event_break
                SET calendar_id = :calendar_id, external_uid = :uid
                WHERE id = (SELECT id
                            FROM station_event_break
                            WHERE station_id = :station_id
                              AND calendar_id IS NULL
                              AND name = :name
                              AND start_date = :start_date
                              AND end_date = :end_date
                            ORDER BY id
                            LIMIT 1)
                  AND NOT EXISTS (SELECT 1
                                  FROM station_event_break
                                  WHERE calendar_id = :calendar_id AND external_uid = :uid);""")
                .single(call().bind("calendar_id", calendar.id())
                        .bind("station_id", calendar.stationId())
                        .bind("uid", entry.uid())
                        .bind("name", entry.name())
                        .bind("start_date", entry.startDate())
                        .bind("end_date", entry.endDate()))
                .update()
                .changed();
    }

    /** Writes an entry as a break, or moves and renames the break it became before. */
    public void upsert(BreakCalendar calendar, CalendarBreak entry) {
        query("""
                INSERT INTO station_event_break(station_id, name, start_date, end_date, calendar_id, external_uid)
                VALUES (:station_id, :name, :start_date, :end_date, :calendar_id, :uid)
                ON CONFLICT (calendar_id, external_uid) WHERE calendar_id IS NOT NULL
                    DO UPDATE SET name       = excluded.name,
                                  start_date = excluded.start_date,
                                  end_date   = excluded.end_date;""")
                .single(call().bind("station_id", calendar.stationId())
                        .bind("name", entry.name())
                        .bind("start_date", entry.startDate())
                        .bind("end_date", entry.endDate())
                        .bind("calendar_id", calendar.id())
                        .bind("uid", entry.uid()))
                .insert();
    }

    /** The entries of a calendar as they became breaks, hidden ones and those that are over included. */
    public List<CalendarBreak> findEntries(int calendarId) {
        return query("""
                SELECT external_uid, name, start_date, end_date
                FROM station_event_break
                WHERE calendar_id = :calendar_id
                ORDER BY id;""")
                .single(call().bind("calendar_id", calendarId))
                .map(row -> new CalendarBreak(
                        row.getString("external_uid"),
                        row.getString("name"),
                        row.getObject("start_date", LocalDate.class),
                        row.getObject("end_date", LocalDate.class)))
                .all();
    }

    /** Files the break an entry became under what the calendar recognises the entry by from now on. */
    public void rekey(int calendarId, String uid, String newUid) {
        query("""
                UPDATE station_event_break
                SET external_uid = :new_uid
                WHERE calendar_id = :calendar_id AND external_uid = :uid;""")
                .single(call().bind("calendar_id", calendarId).bind("uid", uid).bind("new_uid", newUid))
                .update();
    }

    /** Hands the break one entry became over to the station, or removes it where it was set aside. */
    public void releaseEntry(int calendarId, String uid) {
        query("""
                DELETE FROM station_event_break
                WHERE calendar_id = :calendar_id AND external_uid = :uid AND hidden;""")
                .single(call().bind("calendar_id", calendarId).bind("uid", uid))
                .delete();
        query("""
                UPDATE station_event_break
                SET calendar_id = NULL, external_uid = NULL
                WHERE calendar_id = :calendar_id AND external_uid = :uid;""")
                .single(call().bind("calendar_id", calendarId).bind("uid", uid))
                .update();
    }

    /** Removes the break one entry became. */
    public void deleteEntry(int calendarId, String uid) {
        query("DELETE FROM station_event_break WHERE calendar_id = :calendar_id AND external_uid = :uid;")
                .single(call().bind("calendar_id", calendarId).bind("uid", uid))
                .delete();
    }

    /** Removes the breaks of a calendar that are not over. */
    public void deleteBreaksFrom(int calendarId, LocalDate today) {
        query("DELETE FROM station_event_break WHERE calendar_id = :calendar_id AND end_date >= :today;")
                .single(call().bind("calendar_id", calendarId).bind("today", today))
                .delete();
    }

    /** Hands the breaks of a calendar over to the station, except those it had set aside, which go. */
    public void releaseBreaks(int calendarId) {
        query("DELETE FROM station_event_break WHERE calendar_id = :calendar_id AND hidden;")
                .single(call().bind("calendar_id", calendarId))
                .delete();
        query("""
                UPDATE station_event_break
                SET calendar_id = NULL, external_uid = NULL
                WHERE calendar_id = :calendar_id;""").single(call().bind("calendar_id", calendarId)).update();
    }

    /** The breaks of all calendars of a station that it set aside, in order of their first day. */
    public List<EventBreak> findHidden(int stationId) {
        return query("""
                SELECT %s
                FROM station_event_break
                WHERE station_id = :station_id AND hidden
                ORDER BY start_date, id;""", EventBreakRepository.COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(EventBreak.map())
                .all();
    }

    /** Sets a break aside or brings it back. */
    public void setHidden(int breakId, boolean hidden) {
        query("UPDATE station_event_break SET hidden = :hidden WHERE id = :id;")
                .single(call().bind("id", breakId).bind("hidden", hidden))
                .update();
    }
}
