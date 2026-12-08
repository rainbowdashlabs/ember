/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import MarkedEnumeration from '@/components/quiz/questioncard/questioninputcard/MarkedEnumeration.vue'
import type {QuizQuestion, QuizTestAnswer} from '@/api/generated/schema'

/** The entries of an enumeration as handed in, each marked by the grader's rules, with the answers still missing. */
const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer | undefined
}>()

const text = computed(() => {
  if (!props.answer) return ''
  try {
    const parsed = JSON.parse(props.answer.answer || '{}') as {items?: string[]}
    return (parsed.items ?? []).join('\n')
  } catch {
    return ''
  }
})
</script>

<template>
  <MarkedEnumeration :config="(question.config ?? {}) as Record<string, unknown>" :text="text" />
</template>
