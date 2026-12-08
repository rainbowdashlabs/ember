/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { QuizQuestionType } from '@/api/generated/schema'
import { wordDiff, type DiffPart } from '@/util/wordDiff'
import { answerLinesOf } from './answerLines'

/**
 * What a rewrite changed in a question: its text and its answers, word by word, with removed words struck through
 * and new ones highlighted. Answers are compared by their place, so a new or dropped answer shows whole.
 */
const props = defineProps<{
  type: QuizQuestionType
  beforeTitle: string
  beforeConfig: Record<string, unknown>
  afterTitle: string
  afterConfig: Record<string, unknown>
}>()

const { t } = useI18n()

const titleParts = computed(() => wordDiff(props.beforeTitle, props.afterTitle))
const answerRows = computed<DiffPart[][]>(() => {
  const before = answerLinesOf(props.type, props.beforeConfig)
  const after = answerLinesOf(props.type, props.afterConfig)
  return Array.from({ length: Math.max(before.length, after.length) }, (_, index) => {
    const old = before[index]
    const now = after[index]
    if (old === undefined) return [{ text: now ?? '', kind: 'added' }]
    if (now === undefined) return [{ text: old, kind: 'removed' }]
    return wordDiff(old, now)
  })
})
const unchanged = computed(() => [titleParts.value, ...answerRows.value].every(row => row.every(part => part.kind === 'same')))

function partClass(part: DiffPart): string {
  if (part.kind === 'added') return 'rounded-sm bg-success/20 text-success'
  if (part.kind === 'removed') return 'text-error line-through'
  return ''
}
</script>

<template>
  <div class="space-y-1 rounded-theme border border-(--border) p-3 text-sm" data-testid="question-rewrite-diff">
    <p class="text-xs font-medium text-(--text-muted)">{{ t('quiz.regenerate.changes') }}</p>
    <p v-if="unchanged" class="text-(--text-muted)">{{ t('quiz.regenerate.unchanged') }}</p>
    <template v-else>
      <p class="font-medium whitespace-pre-wrap" data-testid="question-rewrite-title">
        <span v-for="(part, index) in titleParts" :key="index" :class="partClass(part)" :data-kind="part.kind">{{ part.text }}</span>
      </p>
      <ul class="space-y-0.5">
        <li v-for="(row, rowIndex) in answerRows" :key="rowIndex" class="whitespace-pre-wrap" data-testid="question-rewrite-answer">
          <span v-for="(part, index) in row" :key="index" :class="partClass(part)" :data-kind="part.kind">{{ part.text }}</span>
        </li>
      </ul>
    </template>
  </div>
</template>
