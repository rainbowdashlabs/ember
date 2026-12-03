/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import GapTextView from './GapTextView.vue'

/**
 * What names a question in a list: its title, or for a gap question, whose title is the same for all of
 * them, its text with the answers highlighted.
 */
const props = defineProps<{
  question: Pick<QuizQuestion, 'title' | 'quizQuestionType' | 'config'>
}>()

const gapText = computed(() => {
  if (props.question.quizQuestionType !== QuizQuestionType.FILL_IN_THE_BLANK) return null
  const text = (props.question.config as Record<string, unknown> | null)?.text
  return typeof text === 'string' && text.trim() ? text : null
})
</script>

<template>
  <GapTextView v-if="gapText" :text="gapText" show-answers class="font-medium"/>
  <span v-else class="font-medium">{{ question.title }}</span>
</template>
