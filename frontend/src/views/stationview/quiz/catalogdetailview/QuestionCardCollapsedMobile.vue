/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import QuestionShareBadge from '@/components/quiz/QuestionShareBadge.vue'
import QuestionAiMenu from '@/components/quiz/QuestionAiMenu.vue'
import type { QuestionAiAction } from '@/components/quiz/questionAiAction'
import QuestionHeadline from '@/components/quiz/QuestionHeadline.vue'
import { useI18n } from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import QuestionSourceBadge from '@/components/quiz/QuestionSourceBadge.vue'
import DifficultyBadge from '@/components/quiz/DifficultyBadge.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import type { QuizQuestion } from '@/api/generated/schema'

/**
 * A question of the catalogue, folded, on a phone. Its text opens the editor when pressed, which is
 * a pointer's shortcut to the edit button under it.
 */
defineProps<{
  question: QuizQuestion
  selected: boolean
  categoryName: string
}>()

const emit = defineEmits<{
  toggleSelect: []
  edit: []
  ai: [action: QuestionAiAction]
  delete: []
}>()

const { t } = useI18n()
</script>

<template>
  <div class="space-y-2">
    <div class="flex items-center gap-2 cursor-pointer" @click.stop>
      <CheckboxInput :model-value="selected" @update:model-value="emit('toggleSelect')"/>
      <div class="flex-1" role="presentation" @click="emit('edit')">
        <div class="flex items-center gap-1.5 flex-wrap mb-0.5">
          <InfoBadge>{{ t(`quiz.questionTypes.${question.quizQuestionType}`) }}</InfoBadge>
          <SecondaryBadge>{{ categoryName }}</SecondaryBadge>
          <QuestionSourceBadge :source="question.source"/>
          <DifficultyBadge v-if="question.difficulty" :difficulty="question.difficulty"/>
          <QuestionShareBadge :question-id="question.id"/>
          <span class="text-xs text-(--text-muted)">{{ question.points }} {{ t('quiz.questions.points') }}</span>
        </div>
        <QuestionHeadline :question="question"/>
      </div>
    </div>
    <slot name="answers"/>
    <div class="flex items-center justify-end gap-2 border-t border-bg-light-accent dark:border-bg-dark-accent pt-2 mt-2">
      <QuestionAiMenu :type="question.quizQuestionType" @choose="action => emit('ai', action)" />
      <SecondaryButton :icon="['fas', 'pen']" @click="emit('edit')">
        {{ t('common.edit') }}
      </SecondaryButton>
      <DeleteButton @click="emit('delete')" />
    </div>
  </div>
</template>
