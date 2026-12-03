/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SectionLabel from '@/components/typography/SectionLabel.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import AuthImage from '@/components/display/AuthImage.vue'
import {QuizQuestionType, type QuizQuestion, type QuizTestAnswer} from '@/api/generated/schema'
import {quiz} from '@/api'

const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer | undefined
  index: number
  points: number
}>()

const {t} = useI18n()

/** A picture question draws its picture in the review below, so the header leaves it out. */
const showsPicture = computed(() => Boolean(props.question.imageUrl)
  && props.question.quizQuestionType !== QuizQuestionType.IMAGE_LABEL
  && props.question.quizQuestionType !== QuizQuestionType.IMAGE_MATCH)
</script>

<template>
  <div>
    <div class="flex items-center gap-2 mb-1">
      <SectionLabel>
        {{ props.index + 1 }}.
        {{ t(`quiz.questionTypes.${props.question.quizQuestionType}`) }}
      </SectionLabel>
      <span class="text-xs text-(--text-muted)">
        ({{ props.question.points }} {{ t('quiz.points') }})
      </span>
      <SuccessBadge v-if="props.answer?.graded">
        {{ props.points }}P
      </SuccessBadge>
    </div>
    <p class="font-medium">{{ props.question.title }}</p>
    <AuthImage
      v-if="showsPicture"
      :src="quiz.questionImageUrl(props.question.id, 300)"
      class="max-h-48 rounded-lg object-contain mt-2"
      alt=""
    />
  </div>
</template>
