/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import SelectionToggleButton from '@/components/button/SelectionToggleButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {RemoteDay, RemoteDayCount} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogSource} from '@/composables/useCatalogSource'
import {formatDate, todayIsoDate} from '@/util/format'
import CalendarLegend from './CalendarLegend.vue'
import {inChosen, isSetRow, monthCells, monthOf, pickDay, rowKey, type CalendarCell} from './calendarCells'
import MonthGrid, {type GridCell} from './MonthGrid.vue'

/**
 * What is free of a product on each day of a month. A day is green where everything looked
 * at is free, amber where some is, grey where nothing is or the station lends nothing. Two clicks pick
 * the days, which then hold for the whole catalog.
 */
const props = defineProps<{
  stationUid: string
  inventoryId: number
  /** One single piece to show alone, or undefined for the whole product. */
  itemId?: number
  /** What each row is called, keyed by {@link rowKey}; only rows named here can be picked alone. */
  rows: {key: string; label: string}[]
  /** The chosen days, the last one empty while only the first is set. */
  dateFrom: string
  dateTo: string
  /** The row to open on, such as the set a page was opened for, or undefined for all rows together. */
  initialRow?: string
  /** The catalog the gear comes from, where it is not the one of the page. */
  source?: CatalogSource
}>()

const emit = defineEmits<{
  pick: [from: string, to: string]
}>()

const {t} = useI18n()
const source = useCatalogSource(() => props.source)
const month = ref(monthOf(props.dateFrom || todayIsoDate()))
const choice = ref(props.initialRow ?? 'all')
watch(() => props.initialRow, row => { choice.value = row ?? 'all' })
const days = ref<RemoteDay[]>([])

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const answer = await source.value.getProductDays(props.stationUid, props.inventoryId, month.value, props.itemId)
  if (isCurrent()) days.value = answer.days
})
watch([month, source, () => props.stationUid, () => props.inventoryId, () => props.itemId], () => {
  days.value = []
  void reload()
})

const labels = computed(() => new Map(props.rows.map(row => [row.key, row.label])))
const cells = computed<GridCell[]>(() => monthCells(days.value, choice.value).map(cell => cell.kind === 'blank' ? cell : {
  ...cell, look: STATE_CLASS[cell.state] ?? '', label: describe(cell), chosen: chosen(cell.day),
}))

function describe(cell: Extract<CalendarCell, {kind: 'day'}>): string {
  const text = describeCounts(cell)
  return chosen(cell.day) ? `${text} (${t('lendingCalendar.chosen')})` : text
}

function describeCounts(cell: Extract<CalendarCell, {kind: 'day'}>): string {
  if (cell.state === 'blocked') return t('lendingCalendar.dayBlocked', {day: formatDate(cell.day)})
  const lines = cell.counts.filter(count => !isSetRow(count) || labels.value.has(rowKey(count))).map((count: RemoteDayCount) => t('lendingCalendar.countLine', {
    name: labels.value.get(rowKey(count)) ?? '',
    free: count.free,
    offered: count.offered,
  }))
  return `${formatDate(cell.day)}: ${lines.join(', ')}`
}

const STATE_CLASS: Record<string, string> = {
  all: 'bg-success/25',
  some: 'bg-info/30',
  none: 'bg-bg-light-accent dark:bg-bg-dark-accent text-(--text-muted)',
  blocked: 'blocked-hatch text-(--text-muted)',
}

function chosen(day: string): boolean {
  return inChosen(day, props.dateFrom, props.dateTo)
}

function pick(day: string) {
  const next = pickDay(day, props.dateFrom, props.dateTo)
  emit('pick', next.from, next.to)
}
</script>

<template>
  <section class="space-y-3 rounded-theme border border-(--border) p-4" data-testid="lending-calendar">
    <MonthGrid v-model:month="month" :title="t('lendingCalendar.title')" :cells="cells" :loading="loading" @pick="pick">
      <div v-if="rows.length > 1" class="flex flex-wrap gap-1" role="group" :aria-label="t('lendingCalendar.title')">
        <SelectionToggleButton v-for="row in [{key: 'all', label: t('lendingCalendar.all')}, ...rows]" :key="row.key"
                               :selected="choice === row.key" @toggle="choice = row.key">
          {{ row.label }}
        </SelectionToggleButton>
      </div>
      <FailureAlert :failure="failure"/>
    </MonthGrid>
    <CalendarLegend/>
    <MutedText tag="p">{{ t('lendingCalendar.pickHint') }}</MutedText>
  </section>
</template>
