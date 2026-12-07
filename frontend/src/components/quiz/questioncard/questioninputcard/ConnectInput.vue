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

const props = defineProps<{
  config: Record<string, unknown>
  disabled: boolean
  connectPairs: Record<string, string>
  connectRightOrder?: number[]
  /** The config places of the left entries in the order shown; config order when left out. */
  connectLeftOrder?: number[]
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
  leftIdx: number
}

function getLinePoints(): ConnectLine[] {
  if (!connectContainer.value) return []
  const container = connectContainer.value
  const containerRect = container.getBoundingClientRect()
  const lines: ConnectLine[] = []

  for (const [leftIdxStr, rightVal] of Object.entries(shownPairs.value)) {
    if (!rightVal) continue
    const leftIdx = Number(leftIdxStr)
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
      leftIdx,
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

watch(shownPairs, () => nextTick(updateConnectLines), { deep: true })
onMounted(() => nextTick(updateConnectLines))
</script>

<template>
  <div ref="connectContainer" class="relative">
    <svg class="absolute inset-0 w-full h-full pointer-events-none z-10">
      <line
        v-for="line in connectLines"
        :key="line.leftIdx"
        :x1="line.x1" :y1="line.y1" :x2="line.x2" :y2="line.y2"
        class="stroke-primary"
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
