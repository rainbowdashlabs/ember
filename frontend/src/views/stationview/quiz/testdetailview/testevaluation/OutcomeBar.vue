/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {OutcomeTally} from '@/api/generated/schema'

/**
 * Graded answers as one bar split into right, partly right and wrong, with the three counts beside it, so a row
 * shows at a glance how an answer group went. Each count carries its outcome for screen readers.
 */
const props = defineProps<{
  outcomes: OutcomeTally
}>()

const {t} = useI18n()

const total = computed(() => props.outcomes.right + props.outcomes.partly + props.outcomes.wrong)
const parts = computed(() => [
  {key: 'RIGHT', count: props.outcomes.right, colour: 'bg-success'},
  {key: 'PARTLY', count: props.outcomes.partly, colour: 'bg-info'},
  {key: 'WRONG', count: props.outcomes.wrong, colour: 'bg-error'},
].map(part => ({...part, width: total.value > 0 ? (part.count / total.value) * 100 : 0})))
</script>

<template>
  <span class="flex items-center gap-2 text-xs" data-testid="outcome-bar">
    <span class="flex h-2 w-24 shrink-0 overflow-hidden rounded-full bg-(--border)" aria-hidden="true">
      <span v-for="part in parts" :key="part.key" class="block h-full" :class="part.colour" :style="{width: `${part.width}%`}" />
    </span>
    <span v-for="part in parts" :key="part.key" class="tabular-nums" :title="t(`quiz.training.outcome.${part.key}`)">
      <span class="inline-block size-2 rounded-full align-middle" :class="part.colour" aria-hidden="true" />
      <span class="sr-only">{{ t(`quiz.training.outcome.${part.key}`) }}:</span>
      {{ part.count }}
    </span>
  </span>
</template>
