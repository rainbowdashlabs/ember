/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useEventRoutes} from '@/composables/useEventRoutes'
import {events} from '@/api'
import {isRecurringEvent} from '@/api/events'
import type {EventBreak, EventCategory, EventSummary} from '@/api/generated/schema'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import CalendarBreakBar from '@/views/stationview/events/upcomingview/eventscalendar/CalendarBreakBar.vue'
import CalendarDayCell from '@/views/stationview/events/upcomingview/eventscalendar/CalendarDayCell.vue'
import CalendarMultiDayBar from '@/views/stationview/events/upcomingview/eventscalendar/CalendarMultiDayBar.vue'
import {useEventCalendarGrid} from '@/composables/useEventCalendarGrid'
import {contrastingTextColorForHex} from '@/util/contrastColor'
import {formatTime} from '@/util/format'

/**
 * Month-grid calendar of upcoming events. The grid itself - which occurrence falls on which day,
 * how multi-day events are stacked into lanes, and which month is in view - is built by
 * {@link useEventCalendarGrid}; this component renders it and colours the chips by category.
 */
const props = defineProps<{
  allEvents: EventSummary[]
  eventBreaks: EventBreak[]
  selectedCategoryId: string
  searchQuery: string
  categories?: EventCategory[]
}>()

const {t} = useI18n()
const eventRoutes = useEventRoutes()

const {viewYear, viewMonth, weeks, prevMonth, nextMonth, goToToday} = useEventCalendarGrid(
    computed(() => ({
      allEvents: props.allEvents,
      eventBreaks: props.eventBreaks,
      selectedCategoryId: props.selectedCategoryId,
      searchQuery: props.searchQuery,
    })),
)

const monthNames = [
  'Januar',
  'Februar',
  'März',
  'April',
  'Mai',
  'Juni',
  'Juli',
  'August',
  'September',
  'Oktober',
  'November',
  'Dezember',
]
const weekdayHeader = ['Mo', 'Di', 'Mi', 'Do', 'Fr', 'Sa', 'So']

const categoryStyle = computed<Record<number, {bg: string; fg: string}>>(() => {
  const out: Record<number, {bg: string; fg: string}> = {}
  for (const cat of props.categories ?? []) {
    if (!cat.color) continue
    const fg = contrastingTextColorForHex(cat.color)
    if (!fg) continue
    out[cat.id] = {bg: cat.color, fg}
  }
  return out
})

/**
 * The dates cancelled one by one, as `eventId|date`. Read by the calendar itself, because the list of
 * appointments it is handed shows only which series are cancelled as a whole.
 */
const cancelledKeys = ref(new Set<string>())

onMounted(async () => {
  const cancelled = await events.listStationCancelledDates().catch(() => [])
  cancelledKeys.value = new Set(cancelled.map(entry => `${entry.eventId}|${entry.cancellation.date}`))
})

/** Whether an appointment is off on this date, on its own or with its whole series. */
function isCancelled(ev: EventSummary, date: string): boolean {
  return ev.seriesCancelled || cancelledKeys.value.has(`${ev.id}|${date}`)
}

function chipStyle(ev: EventSummary): {backgroundColor: string; color: string} | undefined {
  if (ev.categoryId == null) return undefined
  const s = categoryStyle.value[ev.categoryId]
  if (!s) return undefined
  return {backgroundColor: s.bg, color: s.fg}
}

/**
 * The page a chip opens: a repeating appointment carries the day it was pressed on, so the reader
 * lands on the occurrence they were looking at rather than on the first of the series.
 */
function detailRoute(ev: EventSummary, date: string) {
  if (isRecurringEvent(ev.eventType)) {
    return {name: eventRoutes.detailOnDate, params: {id: ev.id, date}}
  }
  return {name: eventRoutes.detail, params: {id: ev.id}}
}
</script>

<template>
  <NeutralContainer :padded="false" class="space-y-2 sm:space-y-3 p-1 sm:p-4">
    <div class="flex items-center justify-between gap-2 flex-wrap px-1 sm:px-0">
      <div class="flex items-center gap-2 flex-wrap">
        <SecondaryButton :icon="['fas', 'chevron-left']" :title="t('eventsUpcoming.calendarPrev')" @click="prevMonth">
          <span class="sr-only">{{ t('eventsUpcoming.calendarPrev') }}</span>
        </SecondaryButton>
        <span class="font-semibold text-base whitespace-nowrap min-w-32 text-center">
          {{ monthNames[viewMonth] }} {{ viewYear }}
        </span>
        <SecondaryButton :icon="['fas', 'chevron-right']" :title="t('eventsUpcoming.calendarNext')" @click="nextMonth">
          <span class="sr-only">{{ t('eventsUpcoming.calendarNext') }}</span>
        </SecondaryButton>
      </div>
      <SecondaryButton :icon="['fas', 'calendar']" @click="goToToday">
        {{ t('eventsUpcoming.calendarToday') }}
      </SecondaryButton>
    </div>

    <div class="grid grid-cols-7 gap-0.5 sm:gap-1 text-[10px] sm:text-xs font-semibold text-(--text-muted)">
      <div v-for="d in weekdayHeader" :key="d" class="text-center py-1">{{ d }}</div>
    </div>

    <div class="space-y-0.5 sm:space-y-1">
      <div
          v-for="(week, weekIdx) in weeks"
          :key="weekIdx"
          class="grid grid-cols-7 gap-0.5 sm:gap-1"
          :style="{
            gridTemplateRows: `auto ${'1.25rem '.repeat(week.laneCount)}1fr`,
          }"
      >
        <CalendarDayCell
            v-for="(cell, dayIdx) in week.days"
            :key="cell.iso"
            :cell="cell"
            :day-idx="dayIdx"
            :lane-count="week.laneCount"
            :chip-style="chipStyle"
            :detail-route="detailRoute"
            :format-time="formatTime"
            :is-cancelled="isCancelled"
        />
        <CalendarBreakBar v-for="bar in week.breakBars" :key="`break-${bar.eventBreak.id}`" :bar="bar"/>
        <CalendarMultiDayBar
            v-for="(bar, barIdx) in week.bars"
            :key="`bar-${weekIdx}-${barIdx}`"
            :bar="bar"
            :chip-style="chipStyle"
            :detail-route="detailRoute"
            :format-time="formatTime"
            :is-cancelled="isCancelled"
        />
      </div>
    </div>
  </NeutralContainer>
</template>
