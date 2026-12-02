/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import ReadonlyQuestionCard from './ReadonlyQuestionCard.vue'
import type { QuizCategory, QuizQuestion } from '@/api/generated/schema'

defineProps<{
  questions: QuizQuestion[]
  categories: QuizCategory[]
  /** Whether the questions' pictures can be fetched, which only works for the reader's own station's catalog. */
  showPictures: boolean
}>()

const { t } = useI18n()
</script>

<template>
  <div v-if="questions.length > 0" class="space-y-3">
    <SubHeader>{{ t('quiz.questions.title') }}</SubHeader>
    <div class="space-y-2">
      <ReadonlyQuestionCard v-for="q in questions" :key="q.id" :question="q" :categories="categories" :show-pictures="showPictures" />
    </div>
  </div>
</template>
