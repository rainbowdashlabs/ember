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
import MutedIconButton from '@/components/button/MutedIconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import QuestionSourceBadge from '@/components/quiz/QuestionSourceBadge.vue'
import DifficultyBadge from '@/components/quiz/DifficultyBadge.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type { QuizQuestion } from '@/api/generated/schema'

/**
 * A question of the catalogue, folded, on a wide screen. Its text opens the editor when pressed,
 * which is a pointer's shortcut to the edit button beside it.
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
    <div class="flex items-center justify-between gap-4">
      <div class="flex items-center gap-2 shrink-0" @click.stop>
        <CheckboxInput :model-value="selected" @update:model-value="emit('toggleSelect')"/>
      </div>
      <div class="flex-1 min-w-0 space-y-0.5 cursor-pointer" role="presentation" @click="emit('edit')">
        <div class="flex items-center gap-1.5 flex-wrap">
          <InfoBadge>{{ t(`quiz.questionTypes.${question.quizQuestionType}`) }}</InfoBadge>
          <SecondaryBadge>{{ categoryName }}</SecondaryBadge>
          <QuestionSourceBadge :source="question.source"/>
          <DifficultyBadge v-if="question.difficulty" :difficulty="question.difficulty"/>
          <QuestionShareBadge :question-id="question.id"/>
          <MutedText>{{ question.points }} {{ t('quiz.questions.points') }}</MutedText>
        </div>
        <QuestionHeadline :question="question"/>
        <MutedText v-if="question.description" tag="p" class="truncate">{{ question.description }}</MutedText>
      </div>
      <div class="flex items-center gap-2 shrink-0" @click.stop>
        <QuestionAiMenu :type="question.quizQuestionType" @choose="action => emit('ai', action)" />
        <MutedIconButton :icon="['fas', 'pen']" :label="t('common.edit')" @click="emit('edit')" />
        <DeleteButton @click="emit('delete')" />
      </div>
    </div>
    <slot name="answers"/>
  </div>
</template>
