/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import NumberInput from '@/components/input/number/NumberInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import AiDifficultyRangeSelect from '@/components/quiz/AiDifficultyRangeSelect.vue'
import { AI_WRITTEN_TYPES } from '@/components/quiz/aiWrittenTypes'
import type { DifficultyRange, QuizCategory, QuizQuestionType } from '@/api/generated/schema'

/** What the agent's questions may be: their category, how many, how hard, and of which types. */
const category = defineModel<string>('category', { required: true })
const count = defineModel<number>('count', { required: true })
const difficulty = defineModel<DifficultyRange>('difficulty', { required: true })
const types = defineModel<QuizQuestionType[]>('types', { required: true })

defineProps<{
  /** The categories the questions may go into; the agent may pick another of them per question. */
  categories: readonly QuizCategory[]
}>()

const { t } = useI18n()

function toggleType(type: QuizQuestionType) {
  types.value = types.value.includes(type) ? types.value.filter(each => each !== type) : [...types.value, type]
}
</script>

<template>
  <div class="space-y-4">
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.start.category') }}</FieldLabel>
      <SelectInput v-model="category" class="w-full" data-testid="agent-category">
        <option value="">{{ t('quiz.questions.noCategory') }}</option>
        <option v-for="entry in categories" :key="entry.id" :value="String(entry.id)">{{ entry.name }}</option>
      </SelectInput>
    </div>
    <div class="grid gap-4 sm:grid-cols-2">
      <div class="space-y-1">
        <FieldLabel>{{ t('agent.start.count') }}</FieldLabel>
        <NumberInput v-model="count" data-testid="agent-count" />
      </div>
      <div class="space-y-1">
        <FieldLabel>{{ t('agent.start.difficulty') }}</FieldLabel>
        <AiDifficultyRangeSelect v-model="difficulty" />
      </div>
    </div>
    <fieldset class="space-y-1">
      <legend class="text-sm font-medium">{{ t('agent.start.types') }}</legend>
      <div class="flex flex-wrap gap-x-4 gap-y-1">
        <label v-for="type in AI_WRITTEN_TYPES" :key="type" class="flex items-center gap-2 text-sm">
          <CheckboxInput
            :model-value="types.includes(type)"
            :data-testid="`agent-type-${type}`"
            @update:model-value="toggleType(type)"
          />
          {{ t(`quiz.questionTypes.${type}`) }}
        </label>
      </div>
    </fieldset>
  </div>
</template>
