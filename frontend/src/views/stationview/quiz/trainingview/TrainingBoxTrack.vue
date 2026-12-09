/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { TrainingVerdict } from '@/api/generated/schema'

/**
 * The five boxes of the learning card box with the one the question landed in filled, in the colour the catalog
 * bar gives that box, and the box it came from outlined. Beside them stands when the question comes back.
 */
const props = defineProps<{
  verdict: TrainingVerdict
}>()

const { t } = useI18n()

const BOX_COLOURS = ['bg-error', 'bg-primary', 'bg-info', 'bg-secondary', 'bg-success']

const boxes = computed(() =>
  BOX_COLOURS.map((colour, index) => {
    const box = index + 1
    const landed = box === props.verdict.boxAfter
    const left = box === props.verdict.boxBefore && !landed
    return {
      box,
      landed,
      classes: landed ? [colour, 'box-land border-transparent'] : left ? ['border-current opacity-60'] : ['border-(--border)'],
    }
  }),
)

const wait = computed(() =>
  props.verdict.waitDays > 0 ? t('quiz.training.waitDays', { days: props.verdict.waitDays }) : t('quiz.training.waitNow'),
)
</script>

<template>
  <span
    class="inline-flex items-center gap-2 text-xs"
    :title="t('quiz.training.boxTitle', { box: verdict.boxAfter })"
    data-testid="training-box-track"
    :data-box="verdict.boxAfter"
  >
    <span class="inline-flex items-center gap-1" aria-hidden="true">
      <span
        v-for="entry in boxes"
        :key="entry.box"
        class="h-3 w-3 rounded-sm border"
        :class="entry.classes"
      />
    </span>
    <span class="sr-only">{{ t('quiz.training.boxTitle', { box: verdict.boxAfter }) }}</span>
    <span data-testid="training-wait">{{ wait }}</span>
  </span>
</template>

<style scoped>
.box-land {
  animation: box-land 0.3s cubic-bezier(0.3, 1.6, 0.5, 1) 0.1s both;
}

@keyframes box-land {
  0% { transform: scale(0.4); }
  100% { transform: scale(1); }
}

@media (prefers-reduced-motion: reduce) {
  .box-land {
    animation: none;
  }
}
</style>
