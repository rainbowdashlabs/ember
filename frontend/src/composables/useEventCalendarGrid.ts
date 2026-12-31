/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { computed, ref, type Ref } from 'vue'
import { isQuarterMonthOf, isRecurringEvent } from '@/api/events'
import { EventType, type EventBreak, type EventSummary } from '@/api/generated/schema'
import { shiftIsoDate, toIsoDate } from '@/util/format'
import { assignLanes } from '@/util/calendarLanes'
import { isInBreak } from '@/util/eventBreaks'

/**
 * One cell of the month grid. Cells outside the visible month are still rendered so the grid
 * keeps its shape, and carry {@code isCurrentMonth: false} so the view can dim them.
 */
export interface DayCell {
  date: Date
  iso: string
  isCurrentMonth: boolean
  isToday: boolean
  /** Whether a break of the organisation covers the day. */
  inBreak: boolean
  events: {event: EventSummary; date: string}[]
}

/**
 * The columns a bar spans in one week row. A bar that leaves the row is clamped to it and flagged
 * so the view can render an open edge.
 */
export interface WeekSpan {
  startCol: number
  endCol: number
  lane: number
  continuesLeft: boolean
  continuesRight: boolean
}

/** A multi-day event drawn as a bar in one week row. */
export interface MultiDayBar extends WeekSpan {
  event: EventSummary
  startIso: string
}

/** A break, such as school holidays, drawn as a bar above the appointments of one week row. */
export interface BreakBar extends WeekSpan {
  eventBreak: EventBreak
}

export interface Week {
  days: DayCell[]
  breakBars: BreakBar[]
  bars: MultiDayBar[]
  laneCount: number
}

export interface CalendarSource {
  allEvents: EventSummary[]
  eventBreaks: EventBreak[]
  selectedCategoryId: string
  searchQuery: string
}

function isoToYmd(iso: string): [number, number, number] {
  const [y, m, d] = iso.split('-').map(Number) as [number, number, number]
  return [y, m - 1, d]
}

/**
 * Builds the month grid the calendar renders: which events fall on which day, which multi-day
 * events span which columns, and which month is in view.
 *
 * Occurrences are unrolled in the browser from the full event list rather than requested per
 * month - one-time events match their start date, recurring patterns are derived from
 * {@code dayOfWeek} and the date's position in the month or year. Event breaks are bars of their
 * own above the appointments and suspend the recurring ones.
 */
export function useEventCalendarGrid(source: Ref<CalendarSource>) {
  const today = new Date()
  const todayIso = toIsoDate(today)
  const viewYear = ref(today.getFullYear())
  const viewMonth = ref(today.getMonth())

  function matchesFilters(ev: EventSummary): boolean {
    const {selectedCategoryId, searchQuery} = source.value
    if (selectedCategoryId && ev.categoryId !== Number(selectedCategoryId)) return false
    if (!searchQuery) return true
    const q = searchQuery.toLowerCase()
    return !!(ev.name?.toLowerCase().includes(q) || ev.description?.toLowerCase().includes(q))
  }

  /**
   * Whether an appointment belongs in the grid.
   *
   * <p>Only the reader's own filters decide that. Who may know an appointment exists is settled by
   * the server, which does not hand over what it hides, and an appointment somebody may see but not
   * answer belongs in the calendar as much as any other.
   */
  function isVisible(ev: EventSummary): boolean {
    return matchesFilters(ev)
  }

  function eventDayDuration(ev: EventSummary): number {
    if (!ev.startTime || !ev.endTime) return 0
    const startDay = toIsoDate(new Date(ev.startTime))
    const endDay = toIsoDate(new Date(ev.endTime))
    if (endDay <= startDay) return 0
    return Math.round(
        (Date.UTC(...isoToYmd(endDay)) - Date.UTC(...isoToYmd(startDay))) / (24 * 3600 * 1000),
    )
  }

  /**
   * Whether a repeating appointment starts on this day. A break suspends it, while a one-time
   * appointment put into a break stands, the way the server reads both.
   */
  function recurringOccurrenceStartsOn(ev: EventSummary, date: Date): boolean {
    if (!isRecurringEvent(ev.eventType) || isInBreak(source.value.eventBreaks, toIsoDate(date))) return false
    const dow = date.getDay() === 0 ? 7 : date.getDay()
    if (!ev.dayOfWeek || ev.dayOfWeek !== dow) return false
    const dayOfMonth = date.getDate()
    const month = date.getMonth()
    if (ev.eventType === EventType.RECURRING) return true
    if (ev.eventType === EventType.MONTHLY_FIRST) return dayOfMonth <= 7
    if (ev.eventType === EventType.QUARTERLY) return dayOfMonth <= 7 && isQuarterMonthOf(ev, date.getFullYear(), month)
    if (ev.eventType === EventType.YEARLY && ev.startTime) {
      const ref = new Date(ev.startTime)
      return ref.getMonth() === month && ref.getDate() === dayOfMonth
    }
    return false
  }

  function singleDayEventsForDate(date: Date): {event: EventSummary; date: string}[] {
    const dateStr = toIsoDate(date)
    const result: {event: EventSummary; date: string}[] = []
    for (const ev of source.value.allEvents) {
      if (!isVisible(ev) || eventDayDuration(ev) > 0) continue

      if (ev.eventType === EventType.ONE_TIME) {
        if (!ev.startTime) continue
        if (dateStr === toIsoDate(new Date(ev.startTime))) {
          result.push({event: ev, date: dateStr})
        }
        continue
      }
      if (recurringOccurrenceStartsOn(ev, date)) result.push({event: ev, date: dateStr})
    }
    return result.sort((a, b) => (a.event.startTime ?? '').localeCompare(b.event.startTime ?? ''))
  }

  /** The columns a run of days takes in a week, or nothing where it does not reach into it. */
  function clampedSpan(weekDays: DayCell[], startIso: string, endIso: string): WeekSpan | null {
    const weekStart = weekDays[0]?.iso
    const weekEnd = weekDays[weekDays.length - 1]?.iso
    if (!weekStart || !weekEnd || endIso < weekStart || startIso > weekEnd) return null
    const clampStart = startIso < weekStart ? weekStart : startIso
    const clampEnd = endIso > weekEnd ? weekEnd : endIso
    const startCol = weekDays.findIndex(c => c.iso === clampStart) + 1
    const endCol = weekDays.findIndex(c => c.iso === clampEnd) + 1
    if (startCol < 1 || endCol < 1) return null
    return {
      startCol,
      endCol,
      lane: 0,
      continuesLeft: startIso < weekStart,
      continuesRight: endIso > weekEnd,
    }
  }

  function barStartDates(ev: EventSummary, weekStart: string, weekEnd: string, dur: number): string[] {
    if (ev.eventType === EventType.ONE_TIME) {
      if (!ev.startTime) return []
      return [toIsoDate(new Date(ev.startTime))]
    }
    if (!isRecurringEvent(ev.eventType)) return []
    const starts: string[] = []
    let cursor = new Date(shiftIsoDate(weekStart, -dur) + 'T12:00:00')
    const stop = new Date(weekEnd + 'T12:00:00')
    while (cursor.getTime() <= stop.getTime()) {
      if (recurringOccurrenceStartsOn(ev, cursor)) starts.push(toIsoDate(cursor))
      cursor = new Date(cursor.getTime() + 24 * 3600 * 1000)
    }
    return starts
  }

  /**
   * Stacks overlapping bars so none is drawn on top of another, in order of their first column.
   *
   * @param firstLane the topmost lane they may take, below whatever is drawn above them
   */
  function placeInLanes(bars: WeekSpan[], firstLane: number) {
    bars.sort((a, b) => a.startCol - b.startCol || a.endCol - b.endCol)
    const lanes = assignLanes(bars.map(bar => ({start: bar.startCol, end: bar.endCol})))
    bars.forEach((bar, index) => { bar.lane = firstLane + lanes[index]! })
  }

  function laneCountOf(bars: WeekSpan[]): number {
    return bars.reduce((count, bar) => Math.max(count, bar.lane + 1), 0)
  }

  /** The breaks reaching into a week. They stay whatever the reader filters the appointments by. */
  function buildBreakBars(weekDays: DayCell[]): BreakBar[] {
    const bars: BreakBar[] = []
    for (const eventBreak of source.value.eventBreaks) {
      const span = clampedSpan(weekDays, eventBreak.startDate, eventBreak.endDate)
      if (span) bars.push({...span, eventBreak})
    }
    placeInLanes(bars, 0)
    return bars
  }

  function buildMultiDayBars(weekDays: DayCell[], firstLane: number): MultiDayBar[] {
    const weekStart = weekDays[0]?.iso
    const weekEnd = weekDays[weekDays.length - 1]?.iso
    if (!weekStart || !weekEnd) return []
    const bars: MultiDayBar[] = []

    for (const ev of source.value.allEvents) {
      if (!isVisible(ev)) continue
      const dur = eventDayDuration(ev)
      if (dur < 1) continue
      for (const startIso of barStartDates(ev, weekStart, weekEnd, dur)) {
        const span = clampedSpan(weekDays, startIso, shiftIsoDate(startIso, dur))
        if (span) bars.push({...span, event: ev, startIso})
      }
    }

    placeInLanes(bars, firstLane)
    return bars
  }

  /**
   * The visible month as week rows. Six rows are laid out so the grid height is stable, and the
   * trailing row is dropped when it belongs entirely to the next month.
   */
  const weeks = computed((): Week[] => {
    const firstOfMonth = new Date(viewYear.value, viewMonth.value, 1)
    const firstWeekdayMon = (firstOfMonth.getDay() + 6) % 7
    const allCells: DayCell[] = []
    for (let i = 0; i < 42; i++) {
      const d = new Date(viewYear.value, viewMonth.value, 1 - firstWeekdayMon + i)
      const iso = toIsoDate(d)
      allCells.push({
        date: d,
        iso,
        isCurrentMonth: d.getMonth() === viewMonth.value && d.getFullYear() === viewYear.value,
        isToday: iso === todayIso,
        inBreak: isInBreak(source.value.eventBreaks, iso),
        events: singleDayEventsForDate(d),
      })
    }
    const lastRow = allCells.slice(35)
    const usedCells = lastRow.every(c => !c.isCurrentMonth) ? allCells.slice(0, 35) : allCells
    const result: Week[] = []
    for (let w = 0; w < usedCells.length; w += 7) {
      const days = usedCells.slice(w, w + 7)
      const breakBars = buildBreakBars(days)
      const bars = buildMultiDayBars(days, laneCountOf(breakBars))
      result.push({days, breakBars, bars, laneCount: laneCountOf([...breakBars, ...bars])})
    }
    return result
  })

  function prevMonth() {
    if (viewMonth.value === 0) {
      viewYear.value--
      viewMonth.value = 11
    } else {
      viewMonth.value--
    }
  }

  function nextMonth() {
    if (viewMonth.value === 11) {
      viewYear.value++
      viewMonth.value = 0
    } else {
      viewMonth.value++
    }
  }

  function goToToday() {
    viewYear.value = today.getFullYear()
    viewMonth.value = today.getMonth()
  }

  return {viewYear, viewMonth, weeks, prevMonth, nextMonth, goToToday}
}
