/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import AppIcon from '@/components/display/AppIcon.vue'
import type { LiveTile } from './liveTiles'

/**
 * The answers of a live quiz question as large coloured tiles with their letters. Once the question is revealed,
 * the right ones keep their colour with a check mark, the others fade, and each shows how many picked it.
 */
const props = defineProps<{
  tiles: LiveTile[]
  /** How many picked each answer, by its place, once revealed. */
  counts?: number[]
  revealed?: boolean
}>()

const most = computed(() => Math.max(1, ...(props.counts ?? [])))

function countOf(tile: LiveTile): number {
  return props.counts?.[tile.place] ?? 0
}
</script>

<template>
  <ul class="grid grid-cols-1 sm:grid-cols-2 gap-4" data-testid="live-tiles">
    <li v-for="tile in tiles" :key="tile.place"
        :class="[tile.colour, revealed && tile.correct === false ? 'opacity-35' : '']"
        class="relative overflow-hidden rounded-xl p-5 flex items-center gap-4 text-2xl sm:text-3xl font-semibold"
        data-testid="live-tile">
      <span class="shrink-0 w-12 h-12 rounded-full bg-black/20 flex items-center justify-center">{{ tile.letter }}</span>
      <span class="flex-1 break-words">{{ tile.label }}</span>
      <AppIcon v-if="revealed && tile.correct" :icon="['fas', 'check-circle']" class="text-4xl" data-testid="live-tile-right"/>
      <span v-if="revealed && counts" class="text-xl tabular-nums" data-testid="live-tile-count">{{ countOf(tile) }}</span>
      <span v-if="revealed && counts" class="absolute left-0 bottom-0 h-2 bg-black/30"
            :style="{ width: `${(countOf(tile) / most) * 100}%` }"/>
    </li>
  </ul>
</template>
