/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import { QuizQuestionSource, type QuizCategory } from '@/api/generated/schema'
import { DIFFICULTY_BANDS } from '@/components/quiz/difficultySpreadCounts'

const type = defineModel<string>('type', {required: true})
const category = defineModel<string>('category', {required: true})
const source = defineModel<string>('source', {required: true})
const difficulty = defineModel<string>('difficulty', {default: ''})
const showAnswers = defineModel<boolean>('showAnswers', {required: true})

defineProps<{
  categories: QuizCategory[]
  typeOptions: { value: string; label: string }[]
  filteredCount: number
  totalCount: number
}>()

const { t } = useI18n()
</script>

<template>
  <div class="grid grid-cols-2 sm:flex items-center gap-2 mb-3">
    <SelectInput v-model="type" class="w-auto text-sm">
      <option value="">{{ t('quiz.questions.allTypes') }}</option>
      <option v-for="opt in typeOptions" :key="opt.value" :value="opt.value">{{ opt.label }}</option>
    </SelectInput>
    <SelectInput v-model="category" class="w-auto text-sm">
      <option value="">{{ t('quiz.questions.allCategories') }}</option>
      <option value="none">{{ t('quiz.questions.noCategory') }}</option>
      <option v-for="cat in categories" :key="cat.id" :value="String(cat.id)">{{ cat.name }}</option>
    </SelectInput>
    <SelectInput v-model="source" class="w-auto text-sm" data-testid="quiz-source-filter">
      <option value="">{{ t('quiz.questions.allSources') }}</option>
      <option v-for="value in Object.values(QuizQuestionSource)" :key="value" :value="value">{{ t(`quiz.questions.source.${value}`) }}</option>
    </SelectInput>
    <SelectInput v-model="difficulty" class="w-auto text-sm" data-testid="quiz-difficulty-filter">
      <option value="">{{ t('quiz.difficulty.filter.all') }}</option>
      <option v-for="band in [...Object.keys(DIFFICULTY_BANDS), 'none']" :key="band" :value="band">{{ t(`quiz.difficulty.filter.${band}`) }}</option>
    </SelectInput>
    <MutedText size="sm">{{ filteredCount }}/{{ totalCount }}</MutedText>
    <FieldLabel inline class="col-span-2 sm:col-span-1 sm:ml-auto">
      <ToggleInput v-model="showAnswers" data-testid="quiz-show-answers" />
      {{ t('quiz.questions.showAnswers') }}
    </FieldLabel>
  </div>
</template>
