/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, useId, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MultiSelectDropdown from '@/components/input/select/MultiSelectDropdown.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import DifficultyRangeField from './DifficultyRangeField.vue'
import type { QuizCatalog, QuizCategory } from '@/api/generated/schema'

/**
 * One question source of a test section: a catalog, the categories of it to draw from (none for the whole
 * catalog), a range of difficulty and how many questions to draw. The count cannot go above the questions the
 * source holds, when that number is known.
 */
const catalogId = defineModel<number | null>('catalogId', {required: true})
const categoryIds = defineModel<number[]>('categoryIds', {required: true})
const questionCount = defineModel<number>('questionCount', {required: true})
const minDifficulty = defineModel<number | null>('minDifficulty', {default: null})
const maxDifficulty = defineModel<number | null>('maxDifficulty', {default: null})

const props = defineProps<{
  catalogs: QuizCatalog[]
  categories: QuizCategory[]
  available?: number | null
}>()

defineEmits<{
  remove: []
}>()

const { t } = useI18n()
const questionCountId = useId()

const categoryOptions = computed(() =>
  props.categories.map(category => ({value: String(category.id), label: category.name})))

const selectedCategories = computed({
  get: () => categoryIds.value.map(String),
  set: (values: string[]) => { categoryIds.value = values.map(Number) },
})

const limited = computed(() => typeof props.available === 'number' && props.available > 0)
const empty = computed(() => props.available === 0)

watch(() => props.available, available => {
  if (typeof available === 'number' && available > 0 && questionCount.value > available) questionCount.value = available
}, {immediate: true})

function onCatalogChange(value: string | number | null | undefined) {
  catalogId.value = value ? Number(value) : null
}

function onQuestionCountChange(value: number | undefined) {
  const count = Math.max(0, value ?? 0)
  questionCount.value = limited.value ? Math.min(count, props.available as number) : count
}
</script>

<template>
  <div class="flex flex-col sm:flex-row sm:flex-wrap gap-2 items-start sm:items-center p-3 rounded border border-bg-light-accent dark:border-bg-dark-accent">
    <SelectInput
        :model-value="String(catalogId ?? '')"
        class="w-full sm:w-auto sm:flex-[1_0_12rem]"
        @update:model-value="onCatalogChange"
    >
      <option value="">{{ t('quiz.sections.selectCatalog') }}</option>
      <option v-for="catalog in props.catalogs" :key="catalog.id" :value="String(catalog.id)">
        {{ catalog.name }}
      </option>
    </SelectInput>

    <MultiSelectDropdown
        v-if="props.categories.length > 0"
        v-model="selectedCategories"
        :options="categoryOptions"
        :placeholder="t('quiz.sections.allCategories')"
        class="flex-1"
        data-testid="source-categories"
    />

    <DifficultyRangeField v-model:min="minDifficulty" v-model:max="maxDifficulty" />

    <div class="flex items-center gap-2">
      <label :for="questionCountId" class="text-xs text-(--text-muted) whitespace-nowrap">{{ t('quiz.sections.questionCount') }}</label>
      <NumberInput :id="questionCountId" :model-value="questionCount" :max="limited ? props.available ?? undefined : undefined" :min="0"
                   class="w-20" data-testid="source-question-count" @update:model-value="onQuestionCountChange" />
      <FieldHint v-if="limited" class="whitespace-nowrap">{{ t('quiz.sections.maxQuestions', {count: props.available}) }}</FieldHint>
      <FieldHint v-else-if="empty" class="whitespace-nowrap">{{ t('quiz.sections.noQuestions') }}</FieldHint>
    </div>

    <DeleteButton @click="$emit('remove')" />
  </div>
</template>
