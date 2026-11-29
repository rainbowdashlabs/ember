/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {BlockScope, type CalendarBar, type CalendarBlock} from '@/api/generated/schema'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {formatDate} from '@/util/format'
import CalendarBarChip from './CalendarBarChip.vue'
import {blockPieceLabel} from '@/components/inventory/blockCover'
import {clashDays, columnsOf, placeSpans, rowBlocks, type PartialBlock, type RowRef} from './calendarGrid'

/**
 * The days of one calendar row: a cell per day that a drag starts or extends a block period on, the
 * blocks taking all of the row hatched across it, a bar per request line and per block taking part of
 * the row in lanes, and a mark on every day that asks for more than the row holds.
 */
const props = defineProps<{
  row: RowRef
  days: string[]
  bars: CalendarBar[]
  /** Every block of the calendar; the row draws those that touch it. */
  blocks: CalendarBlock[]
  /** The days a drag on this row covers so far, highlighted. */
  dragging: {from: string; to: string} | null
  /** Whether a drag may start here. */
  draggable: boolean
  /** The kinds of a product's row, whose shortages the row marks too. */
  kinds?: RowRef[]
}>()

const emit = defineEmits<{
  dragStart: [day: string]
  dragOver: [day: string]
}>()

/** One thing drawn in the lanes: a request line or a block of part of the row. */
type LaneItem = {kind: 'bar'; bar: CalendarBar; from: string; to: string} | ({kind: 'block'} & PartialBlock)

const {t} = useI18n()
const routes = useInventoryRoutes()
const blocked = computed(() => rowBlocks(props.blocks, props.row, props.kinds ?? []))
const placed = computed(() => placeSpans<LaneItem>([
  ...props.bars.map(bar => ({kind: 'bar' as const, bar, from: bar.from, to: bar.to})),
  ...blocked.value.partial.map(part => ({kind: 'block' as const, ...part})),
], props.days))
const lanes = computed(() => Math.max(1, ...placed.value.map(item => item.lane + 1)))
const clashes = computed(() => clashDays(props.bars, props.row, props.days, props.kinds ?? [], props.blocks))
const wholeSpans = computed(() => blocked.value.whole
    .map(block => ({block, columns: columnsOf(block.from, block.to, props.days)}))
    .filter(entry => entry.columns !== null))

function barLabel(bar: CalendarBar): string {
  return t('lendingCalendarPage.barLabel', {
    partner: bar.partner,
    quantity: bar.quantity,
    status: t(`lending.status.${bar.status}`),
    from: formatDate(bar.from),
    to: formatDate(bar.to),
  })
}

function link(bar: CalendarBar) {
  return routes.lendingRequest ? {name: routes.lendingRequest, params: {id: bar.requestId}} : undefined
}

function blockWhat(block: CalendarBlock): string {
  if (block.scope === BlockScope.PIECES) return block.pieces.map(blockPieceLabel).join(', ')
  if (block.scope === BlockScope.STATION) return t('lendingCalendarPage.wholeStation')
  const kind = block.scope === BlockScope.KIND
  if (block.quantity != null) {
    return t(kind ? 'lendingCalendarPage.kindCount' : 'lendingCalendarPage.productCount', {count: block.quantity})
  }
  return t(kind ? 'lendingCalendarPage.thisKind' : 'lendingCalendarPage.thisProduct')
}

function blockLabel(block: CalendarBlock): string {
  const days = {what: blockWhat(block), from: formatDate(block.from), to: formatDate(block.to)}
  return block.reason.trim()
      ? t('lendingCalendarPage.blockLabelReason', {...days, reason: block.reason})
      : t('lendingCalendarPage.blockLabel', days)
}

function start(event: PointerEvent, day: string) {
  if (event.button !== 0 || !props.draggable) return
  emit('dragStart', day)
}

function inDrag(day: string): boolean {
  return !!props.dragging && day >= props.dragging.from && day <= props.dragging.to
}

function laneStyle(item: {start: number; end: number; lane: number}) {
  return {gridColumn: `${item.start} / ${item.end + 1}`, gridRow: item.lane + 1}
}
</script>

<template>
  <div class="relative grid gap-y-1 py-1" :style="{gridTemplateColumns: `repeat(${days.length}, minmax(2rem, 1fr))`, gridTemplateRows: `repeat(${lanes}, 1.5rem)`}">
    <div v-for="(day, index) in days" :key="day" aria-hidden="true" data-testid="lending-calendar-cell" :data-day="day"
         class="border-l border-(--border)" :class="[clashes.has(day) ? 'bg-error/15' : '', inDrag(day) ? 'bg-info/30' : '',
                                                      draggable ? 'cursor-crosshair' : '']"
         :style="{gridColumn: index + 1, gridRow: `1 / span ${lanes}`}"
         @pointerdown.prevent="start($event, day)" @pointerenter="emit('dragOver', day)"/>
    <div v-for="{block, columns} in wholeSpans" :key="`block-${block.id}`" class="blocked-hatch pointer-events-none rounded-theme opacity-80"
         :style="{gridColumn: `${columns!.start} / ${columns!.end + 1}`, gridRow: `1 / span ${lanes}`}" data-testid="lending-calendar-block"/>
    <template v-for="placement in placed" :key="placement.item.kind === 'bar' ? `bar-${placement.item.bar.requestId}-${placement.item.bar.artId}-${placement.lane}` : `part-${placement.item.block.id}`">
      <CalendarBarChip v-if="placement.item.kind === 'bar'" :bar="placement.item.bar" :label="barLabel(placement.item.bar)"
                       :to="link(placement.item.bar)" :style="laneStyle(placement)"/>
      <span v-else :style="laneStyle(placement)" data-testid="lending-calendar-part-block"
            class="pointer-events-none z-10 truncate rounded-theme border border-dashed border-(--text-muted) bg-(--bg) px-1 text-xs leading-6">
        {{ t(placement.item.block.scope === BlockScope.PIECES ? 'lendingCalendarPage.partialPieces' : 'lendingCalendarPage.partialBlock',
             {count: placement.item.count}) }}
      </span>
    </template>
    <span v-for="block in blocked.whole" :key="`block-text-${block.id}`" class="sr-only">{{ blockLabel(block) }}</span>
    <span v-for="part in blocked.partial" :key="`part-text-${part.block.id}`" class="sr-only">{{ blockLabel(part.block) }}</span>
    <span v-for="day in [...clashes]" :key="`clash-${day}`" class="sr-only">{{ t('lendingCalendarPage.clash', {day: formatDate(day)}) }}</span>
  </div>
</template>
