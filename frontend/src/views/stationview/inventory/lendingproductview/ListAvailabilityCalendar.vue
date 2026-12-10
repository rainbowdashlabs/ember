/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, shallowRef, watch} from 'vue'
import {useDebounceFn} from '@vueuse/core'
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SwatchLegend from '@/components/display/SwatchLegend.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {RENTAL_AVAILABILITY_MAX_DAYS, type RentalAvailabilityFetch} from '@/api/publicRental'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDate, isoWeekday, shiftIsoDate, todayIsoDate} from '@/util/format'
import {inChosen, monthOf, pickDay, shiftMonth} from './calendarCells'
import ListDayPanel from './ListDayPanel.vue'
import MonthGrid, {type GridCell} from './MonthGrid.vue'
import {daysBetween, firstMisfit, learnDays, listDayState, needsAsking, nextFreeWindow, type KnownDays, type ListDayState, type ListLine} from './listAvailability'

/**
 * When a whole list is free: each day of a month coloured for exactly the numbers in the list, green where every
 * line fits, amber where some do, grey where none does or nothing is lent that day. A changed number recolours the
 * days at once from what is known, and asks again only where that is not enough. Two clicks pick the days, and a
 * window is taken only where every line fits on every day of it; otherwise the first day that does not fit is
 * marked. The last day clicked shows how each line stands on it.
 */
const props = defineProps<{
  lines: ListLine[]
  /** Asks for the availability of the list over some days. */
  fetchAvailability: RentalAvailabilityFetch
  /** The chosen days, the last one empty while only the first is set. */
  dateFrom: string
  dateTo: string
}>()

const emit = defineEmits<{
  pick: [from: string, to: string]
}>()

const {t} = useI18n()

/** How many stretches of the longest call the search for a free window goes ahead, about a year. */
const SEARCH_STRETCHES = 6
/** How long typing a number has to pause before the days are asked again. */
const LINES_PAUSE_MS = 300
/** How long what is known of the days holds before it is asked again. */
const STALE_AFTER_MS = 60_000

const month = ref(monthOf(props.dateFrom || todayIsoDate()))
const known = shallowRef<KnownDays>(new Map())
const focused = ref<string | null>(null)
const misfit = ref<string | null>(null)
const nothingFree = ref(false)
/** Counts every change to the list or to where it is asked, so an answer to an older list is dropped. */
let generation = 0
let learnedAt = 0

function forget() {
  generation++
  known.value = new Map()
}

/**
 * Asks for every stretch of the days not known for the list as it now is, a call per stretch of at most the longest
 * span. Stops, keeping nothing of the answer, once the list changed or a newer load started while it was asked.
 *
 * @returns whether every stretch is known now
 */
async function ensureKnown(from: string, to: string, isCurrent: () => boolean = () => true): Promise<boolean> {
  if (Date.now() - learnedAt > STALE_AFTER_MS) forget()
  const asking = generation
  for (let start = from; start <= to; start = shiftIsoDate(start, RENTAL_AVAILABILITY_MAX_DAYS)) {
    const last = shiftIsoDate(start, RENTAL_AVAILABILITY_MAX_DAYS - 1)
    const end = last < to ? last : to
    if (!needsAsking(known.value, props.lines, start, end)) continue
    const asked = props.lines.map(({target, quantity}) => ({target, quantity}))
    const answer = await props.fetchAvailability(start, end, asked)
    if (asking !== generation || !isCurrent()) return false
    if (known.value.size === 0) learnedAt = Date.now()
    known.value = learnDays(known.value, start, end, answer, asked)
  }
  return true
}

const monthStart = computed(() => `${month.value}-01`)
const monthEnd = computed(() => shiftIsoDate(`${shiftMonth(month.value, 1)}-01`, -1))
const monthDays = computed(() => daysBetween(monthStart.value, monthEnd.value))

/** Marks the first day of the chosen window that does not fit the list as it now is. */
async function recheckChosen(isCurrent: () => boolean) {
  if (!props.dateFrom) return
  const to = props.dateTo || props.dateFrom
  if (await ensureKnown(props.dateFrom, to, isCurrent)) misfit.value = firstMisfit(known.value, props.lines, props.dateFrom, to)
}

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  if (!await ensureKnown(monthStart.value, monthEnd.value, isCurrent)) return
  await recheckChosen(isCurrent)
})
const reloadAfterPause = useDebounceFn(() => reload(), LINES_PAUSE_MS)
watch(month, () => void reload())
watch(() => props.lines, () => {
  generation++
  nothingFree.value = false
  void reloadAfterPause()
}, {deep: true})
watch(() => props.fetchAvailability, () => {
  forget()
  void reload()
})

const STATE_CLASS: Record<ListDayState, string> = {
  free: 'bg-success/25',
  partly: 'bg-info/30',
  none: 'bg-bg-light-accent dark:bg-bg-dark-accent text-(--text-muted)',
  closed: 'blocked-hatch text-(--text-muted)',
  unknown: 'text-(--text-muted)',
}

/** What a day's state reads as; a day not known reads as being checked only while it is asked for. */
function stateText(state: ListDayState): string {
  if (state === 'unknown' && checking.value) return t('lendingCalendar.checking')
  return t(`lendingCalendar.listState.${state}`)
}

function stateOf(day: string): ListDayState {
  return listDayState(known.value.get(day), props.lines)
}

const cells = computed<GridCell[]>(() => {
  const blanks: GridCell[] = Array.from({length: isoWeekday(monthStart.value) - 1}, (_, index) => ({kind: 'blank', key: `blank-${index}`}))
  return [...blanks, ...monthDays.value.map((day): GridCell => ({
    kind: 'day', key: day, day, number: Number(day.slice(8, 10)), look: STATE_CLASS[stateOf(day)],
    label: t('lendingCalendar.dayLabel', {day: formatDate(day), state: stateText(stateOf(day))}),
    chosen: inChosen(day, props.dateFrom, props.dateTo), marked: day === misfit.value,
  }))]
})

/**
 * Makes the days known for a tap or a search, asking once more with the list as it now is where the list changed or
 * what was known expired while the first answer was on its way, so the tap is not lost.
 */
async function ensureKnownForTap(from: string, to: string): Promise<boolean> {
  return await ensureKnown(from, to) || await ensureKnown(from, to)
}

const {run: pick, running: picking, failure: pickFailure} = useAsyncAction(async (day: string) => {
  focused.value = day
  nothingFree.value = false
  const next = pickDay(day, props.dateFrom, props.dateTo)
  if (!await ensureKnownForTap(next.from, next.to || next.from)) return
  misfit.value = firstMisfit(known.value, props.lines, next.from, next.to || next.from)
  if (misfit.value === null) emit('pick', next.from, next.to)
})

/** Jumps to the nearest window as long as the chosen one, or of one day, in which every line fits every day. */
const {run: findFree, running: searching, failure: searchFailure} = useAsyncAction(async () => {
  const length = props.dateFrom ? daysBetween(props.dateFrom, props.dateTo || props.dateFrom).length : 1
  const from = props.dateFrom ? shiftIsoDate(props.dateFrom, 1) : todayIsoDate()
  const until = shiftIsoDate(from, SEARCH_STRETCHES * RENTAL_AVAILABILITY_MAX_DAYS - 1)
  if (!await ensureKnownForTap(from, until)) return
  const found = nextFreeWindow(known.value, props.lines, from, until, length)
  nothingFree.value = found === null
  if (!found) return
  misfit.value = null
  focused.value = found.from
  month.value = monthOf(found.from)
  emit('pick', found.from, length === 1 ? '' : found.to)
})

const checking = computed(() => loading.value || picking.value || searching.value)

const legend = computed(() => [
  {label: t('lendingCalendar.listState.free'), swatch: STATE_CLASS.free},
  {label: t('lendingCalendar.listState.partly'), swatch: STATE_CLASS.partly},
  {label: t('lendingCalendar.listState.none'), swatch: 'bg-bg-light-accent dark:bg-bg-dark-accent'},
  {label: t('lendingCalendar.listState.closed'), swatch: '', hatched: true},
  {label: t('lendingCalendar.chosen'), swatch: 'ring-2 ring-primary'},
  {label: t('lendingCalendar.misfit'), swatch: 'ring-2 ring-error'},
])
</script>

<template>
  <section class="space-y-3 rounded-theme border border-(--border) p-4" data-testid="lending-list-calendar">
    <MonthGrid v-model:month="month" :title="t('lendingCalendar.listTitle')" :cells="cells" :loading="loading" @pick="pick">
      <MutedText v-if="lines.length === 0" tag="p">{{ t('lendingCalendar.emptyList') }}</MutedText>
      <FailureAlert :failure="failure ?? pickFailure ?? searchFailure"/>
    </MonthGrid>
    <SwatchLegend :entries="legend"/>
    <p v-if="misfit" class="text-sm text-error" data-testid="lending-list-misfit">
      {{ t('lendingCalendar.misfitHint', {day: formatDate(misfit)}) }}
    </p>
    <ListDayPanel v-if="focused && lines.length > 0" :day="focused" :known="known.get(focused)" :lines="lines" :checking="checking"/>
    <div class="flex flex-wrap items-center gap-2">
      <SecondaryButton :icon="['fas', 'magnifying-glass']" :disabled="lines.length === 0 || searching"
                       data-testid="lending-list-next-free" @click="findFree()">
        {{ t('lendingCalendar.nextFree') }}
      </SecondaryButton>
      <MutedText v-if="nothingFree" data-testid="lending-list-nothing-free">{{ t('lendingCalendar.noFreeWindow') }}</MutedText>
    </div>
    <MutedText tag="p">{{ t('lendingCalendar.listPickHint') }}</MutedText>
  </section>
</template>
