/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { DifficultyRange } from '@/api/generated/schema'
import { difficultySpread } from './difficultySpreadCounts'

/**
 * How the rated questions of a catalog spread around its difficulty, as one bar: below, within and above the
 * catalog's range, with the unrated ones after them.
 */
const props = defineProps<{
  catalogDifficulty: DifficultyRange
  difficulties: (number | null | undefined)[]
}>()

const { t } = useI18n()

const spread = computed(() => difficultySpread(props.catalogDifficulty, props.difficulties))
const segments = computed(() => [
  { key: 'below', count: spread.value.below, colour: 'bg-secondary' },
  { key: 'at', count: spread.value.at, colour: 'bg-success' },
  { key: 'above', count: spread.value.above, colour: 'bg-primary' },
  { key: 'unrated', count: spread.value.unrated, colour: 'bg-(--border)' },
].filter(segment => segment.count > 0))
const total = computed(() => segments.value.reduce((sum, segment) => sum + segment.count, 0))
</script>

<template>
  <div v-if="total > 0" class="space-y-1" data-testid="difficulty-spread">
    <div class="flex h-2 overflow-hidden rounded-full">
      <span v-for="segment in segments" :key="segment.key" :class="segment.colour" :style="{ width: `${(segment.count / total) * 100}%` }" />
    </div>
    <ul class="flex flex-wrap gap-x-3 text-xs text-(--text-muted)">
      <li v-for="segment in segments" :key="segment.key" :data-testid="`difficulty-spread-${segment.key}`">
        <span :class="segment.colour" class="mr-1 inline-block h-2 w-2 rounded-full" />{{ t(`quiz.difficulty.spread.${segment.key}`, { count: segment.count }) }}
      </li>
    </ul>
  </div>
</template>
