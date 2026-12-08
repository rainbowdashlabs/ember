/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import QuestionExplanation from '@/components/quiz/QuestionExplanation.vue'
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import QuestionSourceBadge from '@/components/quiz/QuestionSourceBadge.vue'
import ReadonlyQuestionAnswers from './ReadonlyQuestionAnswers.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type { QuizCategory, QuizQuestion } from '@/api/generated/schema'

const props = defineProps<{
  question: QuizQuestion
  categories: QuizCategory[]
  /** Whether the question's picture can be fetched, which only works for the reader's own station's catalog. */
  showPictures: boolean
}>()

const { t } = useI18n()

const categoryName = computed(() => {
  if (!props.question.categoryId) return ''
  return props.categories.find(c => c.id === props.question.categoryId)?.name ?? ''
})
</script>

<template>
  <NeutralContainer class="space-y-2">
    <div class="flex items-center justify-between gap-4">
      <div class="flex-1 min-w-0 space-y-1">
        <div class="flex items-center gap-2 flex-wrap">
          <span class="font-medium">{{ question.title }}</span>
          <InfoBadge>{{ t(`quiz.questionTypes.${question.quizQuestionType}`) }}</InfoBadge>
          <SecondaryBadge v-if="question.categoryId">{{ categoryName }}</SecondaryBadge>
          <QuestionSourceBadge :source="question.source"/>
        </div>
        <p v-if="question.description" class="text-xs text-(--text-muted)">{{ question.description }}</p>
      </div>
      <MutedText size="sm" class="shrink-0">{{ question.points }} {{ t('quiz.questions.points') }}</MutedText>
    </div>
    <ReadonlyQuestionAnswers :question="question" :show-pictures="showPictures" />
    <QuestionExplanation :explanation="question.explanation" />
  </NeutralContainer>
</template>
