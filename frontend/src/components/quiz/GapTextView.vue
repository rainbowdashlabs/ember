/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {gapVariants, parseGapText} from './gapText'

/**
 * A gap question's text with its gaps marked. With answers shown, each gap shows its answer highlighted,
 * as a catalog lists the question; without, each gap is a numbered blank, as the learner meets it.
 */
const props = defineProps<{
  text: string
  showAnswers?: boolean
}>()

const parts = computed(() => parseGapText(props.text))
</script>

<template>
  <span class="whitespace-pre-wrap" data-testid="gap-text">
    <template v-for="(part, index) in parts" :key="index">
      <template v-if="!part.gap">{{ part.text }}</template>
      <mark v-else-if="showAnswers" class="rounded bg-success/15 px-1 text-success" data-testid="gap-answer">{{ gapVariants(part.answer).join(' / ') || part.answer }}</mark>
      <mark v-else class="inline-block min-w-12 rounded border-b-2 border-primary bg-primary/10 px-1 text-center text-xs text-primary"
            data-testid="gap-blank">{{ part.number }}</mark>
    </template>
  </span>
</template>
