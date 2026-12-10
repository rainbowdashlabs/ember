/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { LiveQuizReveal } from '@/api/generated/schema'

/** How a revealed question went, as one bar split into right, partly right, wrong and no answer. */
const props = defineProps<{
  reveal: LiveQuizReveal
}>()

const { t } = useI18n()

const parts = computed(() => {
  const total = Math.max(1, props.reveal.right + props.reveal.partly + props.reveal.wrong + props.reveal.silent)
  return [
    { key: 'right', count: props.reveal.right, colour: 'bg-success', label: t('quiz.live.host.right') },
    { key: 'partly', count: props.reveal.partly, colour: 'bg-warning', label: t('quiz.live.host.partly') },
    { key: 'wrong', count: props.reveal.wrong, colour: 'bg-error', label: t('quiz.live.host.wrong') },
    { key: 'silent', count: props.reveal.silent, colour: 'bg-bg-light-accent dark:bg-bg-dark-accent', label: t('quiz.live.host.silent') },
  ].filter(part => part.count > 0).map(part => ({ ...part, width: `${(part.count / total) * 100}%` }))
})
</script>

<template>
  <div class="flex flex-col gap-2" data-testid="live-outcome">
    <div class="flex h-6 rounded-full overflow-hidden">
      <div v-for="part in parts" :key="part.key" :class="part.colour" :style="{ width: part.width }"/>
    </div>
    <ul class="flex flex-wrap gap-4 text-xl">
      <li v-for="part in parts" :key="part.key" class="flex items-center gap-2" data-testid="live-outcome-part">
        <span :class="part.colour" class="inline-block w-4 h-4 rounded-full"/>
        {{ part.label }}: {{ part.count }}
      </li>
    </ul>
  </div>
</template>
