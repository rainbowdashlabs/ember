/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { CatalogProgress } from '@/api/generated/schema'

/**
 * How far the learner has got in one catalog, as one bar: the questions never seen, then the five boxes from not
 * known yet to well known, with how many are due now.
 */
const props = defineProps<{
  progress: CatalogProgress
}>()

const { t } = useI18n()

const BOX_COLOURS = ['bg-error', 'bg-primary', 'bg-info', 'bg-secondary', 'bg-success']

const segments = computed(() => [
  { key: 'unseen', count: props.progress.unseen, colour: 'bg-(--border)', label: t('quiz.training.progressUnseen', { count: props.progress.unseen }) },
  ...props.progress.boxes.map((count, index) => ({
    key: `box${index + 1}`,
    count,
    colour: BOX_COLOURS[index] ?? 'bg-success',
    label: t('quiz.training.progressBox', { box: index + 1, count }),
  })),
].filter(segment => segment.count > 0))
const total = computed(() => segments.value.reduce((sum, segment) => sum + segment.count, 0))
</script>

<template>
  <div v-if="total > 0" class="space-y-1" data-testid="training-progress">
    <div class="flex h-2 overflow-hidden rounded-full">
      <span
        v-for="segment in segments"
        :key="segment.key"
        :class="segment.colour"
        :style="{ width: `${(segment.count / total) * 100}%` }"
        :title="segment.label"
        :data-testid="`training-progress-${segment.key}`"
      />
    </div>
    <p class="text-xs text-(--text-muted)">{{ t('quiz.training.progressDue', { count: progress.due }) }}</p>
  </div>
</template>
