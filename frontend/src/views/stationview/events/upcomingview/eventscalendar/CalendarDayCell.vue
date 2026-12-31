/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import type {RouteLocationRaw} from 'vue-router'
import EventChipLink from '@/components/navigation/EventChipLink.vue'
import MutedIcon from '@/components/display/MutedIcon.vue'
import EventGroupBand from '../../eventshared/EventGroupBand.vue'
import type {EventSummary} from '@/api/generated/schema'
import type {DayCell} from '@/composables/useEventCalendarGrid'

const props = defineProps<{
  cell: DayCell
  dayIdx: number
  laneCount: number
  chipStyle: (ev: EventSummary) => {backgroundColor: string; color: string} | undefined
  /** Where an appointment's chip leads on the day it falls on, or nothing where it may not be opened. */
  detailRoute: (ev: EventSummary, date: string) => RouteLocationRaw | null
  formatTime: (iso?: string) => string
  /** Whether an appointment is off on a date, which strikes its chip through. */
  isCancelled: (ev: EventSummary, date: string) => boolean
}>()

void props
</script>

<template>
  <div
      class="min-h-16 sm:min-h-24 lg:min-h-28 border border-(--border) rounded p-0.5 sm:p-1.5 flex flex-col gap-0.5 overflow-hidden"
      :class="[
        cell.isCurrentMonth ? 'bg-(--bg)' : 'bg-(--bg-accent) opacity-50',
        cell.isToday ? 'ring-2 ring-primary' : '',
        cell.inBreak ? 'blocked-hatch' : '',
      ]"
      :style="{gridColumn: dayIdx + 1, gridRow: `1 / span ${laneCount + 2}`}"
  >
    <div class="flex items-center justify-between">
      <span
          class="text-xs sm:text-sm font-semibold leading-none"
          :class="cell.isToday ? 'text-primary' : ''"
      >{{ cell.date.getDate() }}</span>
      <span
          v-if="cell.events.length > 3"
          class="text-[9px] sm:text-[10px] text-(--text-muted) font-medium"
      >+{{ cell.events.length - 3 }}</span>
    </div>
    <div :style="{height: `${laneCount * 1.25}rem`}" aria-hidden="true"/>
    <div class="flex flex-col gap-0.5 overflow-hidden min-h-0">
      <EventChipLink
          v-for="evRef in cell.events.slice(0, 3)"
          :key="`${evRef.event.id}-${evRef.date}`"
          :title="`${evRef.event.name}${evRef.event.startTime ? ' · ' + formatTime(evRef.event.startTime) : ''}${evRef.event.eventGroup ? ' · ' + evRef.event.eventGroup.eventGroupName : ''}`"
          :custom-style="chipStyle(evRef.event)"
          :to="detailRoute(evRef.event, evRef.date)"
          :class="{'line-through opacity-60': isCancelled(evRef.event, evRef.date)}"
          :data-cancelled="isCancelled(evRef.event, evRef.date)"
      >
        <MutedIcon v-if="evRef.event.restricted" :icon="['fas', 'lock']" class="mr-0.5 inline"/>
        <EventGroupBand v-if="evRef.event.eventGroup" :event-group="evRef.event.eventGroup" variant="mark"/>
        <span class="hidden sm:inline">{{ formatTime(evRef.event.startTime) }}&nbsp;</span>
        <span>{{ evRef.event.name }}</span>
      </EventChipLink>
    </div>
  </div>
</template>
