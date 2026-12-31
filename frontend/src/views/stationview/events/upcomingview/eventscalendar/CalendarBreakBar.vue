/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import type {BreakBar} from '@/composables/useEventCalendarGrid'
import {breakPeriod} from '@/util/eventBreaks'

/** A break of the organisation across the days it covers in one week, above the appointments. */
defineProps<{
  bar: BreakBar
}>()
</script>

<template>
  <div
      class="relative z-10 self-center overflow-hidden whitespace-nowrap border border-(--border) bg-(--bg-accent) px-1 text-[10px] sm:text-xs leading-tight text-(--text-muted)"
      :class="[
        bar.continuesLeft ? 'rounded-l-none ml-0' : 'rounded-l ml-0.5',
        bar.continuesRight ? 'rounded-r-none mr-0' : 'rounded-r mr-0.5',
      ]"
      :style="{
        gridColumnStart: bar.startCol,
        gridColumnEnd: bar.endCol + 1,
        gridRow: bar.lane + 2,
      }"
      :title="`${bar.eventBreak.name} · ${breakPeriod(bar.eventBreak)}`"
      data-testid="calendar-break"
  >
    <font-awesome-icon :icon="['fas', 'umbrella-beach']" class="mr-0.5 inline h-2.5 w-2.5"/>
    {{ bar.eventBreak.name }}
  </div>
</template>
