/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref, watch, nextTick, onMounted } from 'vue'
import ConnectLeftColumn from './ConnectLeftColumn.vue'
import ConnectRightColumn from './ConnectRightColumn.vue'
import {leftEntriesOf, orderedPlaces, rightEntriesOf} from '../../connectEntries'
import {connectMarks, type Mark} from '@/components/quiz/answerMarks'

const props = defineProps<{
  config: Record<string, unknown>
  disabled: boolean
  connectPairs: Record<string, string>
  connectRightOrder?: number[]
  /** The config places of the left entries in the order shown; config order when left out. */
  connectLeftOrder?: number[]
  /**
   * Whether the solution is shown: each given line turns green or red, and a right pairing that is missing shows as
   * a dashed green line.
   */
  marked?: boolean
}>()

const emit = defineEmits<{
  setConnectPair: [leftIndex: number, rightValue: string]
}>()

const leftEntries = computed(() => leftEntriesOf(props.config))

/** The config place of each left entry by the position it is shown at; answers name entries by config place. */
const leftPlaces = computed(() => orderedPlaces(props.connectLeftOrder, leftEntries.value.length))

const connectLeftItems = computed<string[]>(() => leftPlaces.value.map(place => leftEntries.value[place] ?? ''))

const connectRightItems = computed<string[]>(() => {
  const raw = rightEntriesOf(props.config)
  return orderedPlaces(props.connectRightOrder, raw.length).map(i => raw[i] ?? '')
})

/** The given pairs keyed by the position the left entry is shown at. */
const shownPairs = computed<Record<string, string>>(() => {
  const shown: Record<string, string> = {}
  leftPlaces.value.forEach((place, position) => {
    const right = props.connectPairs[String(place)]
    if (right) shown[String(position)] = right
  })
  return shown
})

function emitPair(position: number, right: string) {
  emit('setConnectPair', leftPlaces.value[position] ?? position, right)
}

const connectContainer = ref<HTMLElement | null>(null)
const selectedLeftIdx = ref<number | null>(null)
const connectDragFrom = ref<number | null>(null)
const connectDragOver = ref<number | null>(null)

const reverseConnectMap = computed<Record<string, number>>(() => {
  const map: Record<string, number> = {}
  for (const [leftIdx, rightVal] of Object.entries(shownPairs.value)) {
    if (rightVal) map[rightVal] = Number(leftIdx)
  }
  return map
})

function isRightConnected(right: string): boolean {
  return right in reverseConnectMap.value
}

function connectPair(leftIdx: number, right: string) {
  const oldLeftIdx = reverseConnectMap.value[right]
  if (oldLeftIdx !== undefined && oldLeftIdx !== leftIdx) {
    emitPair(oldLeftIdx, '')
  }
  emitPair(leftIdx, right)
}

function onLeftClick(leftIdx: number) {
  if (props.disabled) return
  if (selectedLeftIdx.value === leftIdx) {
    selectedLeftIdx.value = null
  } else {
    selectedLeftIdx.value = leftIdx
  }
}

function onRightClick(rightIdx: number) {
  if (props.disabled) return
  const right = connectRightItems.value[rightIdx]
  if (right === undefined) return
  if (selectedLeftIdx.value !== null) {
    connectPair(selectedLeftIdx.value, right)
    selectedLeftIdx.value = null
  } else {
    const connectedLeftIdx = reverseConnectMap.value[right]
    if (connectedLeftIdx !== undefined) {
      emitPair(connectedLeftIdx, '')
    }
  }
}

function onConnectDragStart(e: DragEvent, leftIdx: number) {
  if (props.disabled) return
  connectDragFrom.value = leftIdx
  if (e.dataTransfer) {
    e.dataTransfer.effectAllowed = 'link'
    e.dataTransfer.setData('text/plain', String(leftIdx))
  }
}

function onConnectDragOverRight(e: DragEvent, rightIdx: number) {
  if (connectDragFrom.value === null) return
  e.preventDefault()
  if (e.dataTransfer) e.dataTransfer.dropEffect = 'link'
  connectDragOver.value = rightIdx
}

function onConnectDropRight(e: DragEvent, rightIdx: number) {
  e.preventDefault()
  const right = connectRightItems.value[rightIdx]
  if (connectDragFrom.value !== null && right !== undefined) {
    connectPair(connectDragFrom.value, right)
  }
  connectDragFrom.value = null
  connectDragOver.value = null
}

function onConnectDragEnd() {
  connectDragFrom.value = null
  connectDragOver.value = null
  selectedLeftIdx.value = null
}

function removeConnection(leftIdx: number) {
  if (props.disabled) return
  emitPair(leftIdx, '')
}

interface ConnectLine {
  x1: number
  y1: number
  x2: number
  y2: number
  key: string
  mark: Mark | null
}

/** A line to draw: from the left entry at a shown position to a right term, with the mark it carries. */
interface WantedLine {
  position: number
  right: string
  mark: Mark | null
}

const configPairs = computed(() => ((props.config.pairs as {left: string; right: string}[] | null) ?? []))

/** The lines to draw: the given ones, marked once the solution is shown, and then the missing right ones. */
const wantedLines = computed<WantedLine[]>(() => {
  const marks = props.marked ? connectMarks(configPairs.value, props.connectPairs) : []
  const given = Object.entries(shownPairs.value)
    .filter(([, right]) => right)
    .map(([position, right]) => {
      const place = leftPlaces.value[Number(position)] ?? Number(position)
      const mark: Mark | null = props.marked ? (marks[place]?.mark === 'right' ? 'right' : 'wrong') : null
      return {position: Number(position), right, mark}
    })
  if (!props.marked) return given
  const missing = leftPlaces.value.flatMap((place, position) => {
    const entry = marks[place]
    return entry && entry.mark !== 'right' ? [{position, right: entry.expected, mark: 'missed' as const}] : []
  })
  return [...given, ...missing]
})

function lineClass(mark: Mark | null): string {
  if (mark === 'right' || mark === 'missed') return 'stroke-success'
  if (mark === 'wrong') return 'stroke-error'
  return 'stroke-primary'
}

function getLinePoints(): ConnectLine[] {
  if (!connectContainer.value) return []
  const container = connectContainer.value
  const containerRect = container.getBoundingClientRect()
  const lines: ConnectLine[] = []

  for (const {position: leftIdx, right: rightVal, mark} of wantedLines.value) {
    const rightIdx = connectRightItems.value.indexOf(rightVal)
    if (rightIdx < 0) continue

    const leftEl = container.querySelector(`[data-connect-left="${leftIdx}"]`)
    const rightEl = container.querySelector(`[data-connect-right="${rightIdx}"]`)
    if (!leftEl || !rightEl) continue

    const leftRect = leftEl.getBoundingClientRect()
    const rightRect = rightEl.getBoundingClientRect()

    lines.push({
      x1: leftRect.right - containerRect.left,
      y1: leftRect.top + leftRect.height / 2 - containerRect.top,
      x2: rightRect.left - containerRect.left,
      y2: rightRect.top + rightRect.height / 2 - containerRect.top,
      key: `${leftIdx}-${rightIdx}-${mark ?? 'open'}`,
      mark,
    })
  }
  return lines
}

const connectLines = ref<ConnectLine[]>([])

function updateConnectLines() {
  requestAnimationFrame(() => {
    connectLines.value = getLinePoints()
  })
}

watch(wantedLines, () => nextTick(updateConnectLines), { deep: true })
onMounted(() => nextTick(updateConnectLines))
</script>

<template>
  <div ref="connectContainer" class="relative">
    <svg class="absolute inset-0 w-full h-full pointer-events-none z-10">
      <line
        v-for="line in connectLines"
        :key="line.key"
        :x1="line.x1" :y1="line.y1" :x2="line.x2" :y2="line.y2"
        :class="lineClass(line.mark)"
        :stroke-dasharray="line.mark === 'missed' ? '6 4' : undefined"
        :data-mark="line.mark ?? undefined"
        stroke-width="2"
        stroke-linecap="round"
      />
    </svg>

    <div class="flex items-center justify-between gap-12">
      <ConnectLeftColumn
        :items="connectLeftItems"
        :disabled="disabled"
        :selected-left-idx="selectedLeftIdx"
        :connect-pairs="shownPairs"
        @left-click="onLeftClick"
        @drag-start="onConnectDragStart"
        @drag-end="onConnectDragEnd"
        @remove-connection="removeConnection"
      />
      <ConnectRightColumn
        :items="connectRightItems"
        :disabled="disabled"
        :selected-left-idx="selectedLeftIdx"
        :connect-drag-over="connectDragOver"
        :is-right-connected="isRightConnected"
        @right-click="onRightClick"
        @drag-over="onConnectDragOverRight"
        @drop="onConnectDropRight"
      />
    </div>
  </div>
</template>
