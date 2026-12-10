/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {monthName, weekdayName} from '@/util/format'
import {shiftMonth} from './calendarCells'

/** One cell of a month: a blank before the first weekday, or a day drawn in the look its calendar gives it. */
export type GridCell =
  | {kind: 'blank'; key: string}
  | {kind: 'day'; key: string; day: string; number: number; look: string; label: string; chosen: boolean; marked?: boolean}

/**
 * A month of days under a heading with the month and buttons to the month before and after. Whatever sits between
 * the heading and the days goes in the slot; choosing a day hands it on.
 */
const month = defineModel<string>('month', {required: true})
defineProps<{
  title: string
  cells: GridCell[]
  loading?: boolean
}>()

const emit = defineEmits<{
  pick: [day: string]
}>()

defineSlots<{
  default?(): unknown
}>()

const {t} = useI18n()
const weekdays = [1, 2, 3, 4, 5, 6, 7].map(number => weekdayName(number).slice(0, 2))
const heading = computed(() => {
  const [year = 1970, number = 1] = month.value.split('-').map(Number)
  return `${monthName(number)} ${year}`
})
</script>

<template>
  <div class="space-y-3">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <SubHeader>{{ title }} · {{ heading }}</SubHeader>
      <div class="flex items-center gap-1">
        <IconButton :icon="['fas', 'chevron-left']" :label="t('lendingCalendar.previous')" @click="month = shiftMonth(month, -1)"/>
        <IconButton :icon="['fas', 'chevron-right']" :label="t('lendingCalendar.next')" @click="month = shiftMonth(month, 1)"/>
      </div>
    </div>
    <slot/>
    <div class="grid grid-cols-7 gap-1 text-center" :aria-busy="loading">
      <span v-for="weekday in weekdays" :key="weekday" class="text-xs font-medium text-(--text-muted)">{{ weekday }}</span>
      <template v-for="cell in cells" :key="cell.key">
        <span v-if="cell.kind === 'blank'"/>
        <BareButton v-else class="min-h-10 rounded-theme text-sm" :class="[cell.look,
                    cell.marked ? 'ring-2 ring-error' : cell.chosen ? 'ring-2 ring-primary' : '']" :aria-pressed="cell.chosen"
                    :title="cell.label" :aria-label="cell.label" :data-day="cell.day" @click="emit('pick', cell.day)">
          {{ cell.number }}
        </BareButton>
      </template>
    </div>
  </div>
</template>
