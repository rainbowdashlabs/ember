/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MultiSelectDropdown from '@/components/input/select/MultiSelectDropdown.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import GenerationShapeFields from '@/components/quiz/GenerationShapeFields.vue'
import EntryDifficultyFields from './EntryDifficultyFields.vue'
import { NO_DIFFICULTY } from '@/components/quiz/difficultyRange'
import type {Failure} from '@/util/failure'
import {QuizQuestionType, type DifficultyRange, type GenerationShape} from '@/api/generated/schema'
import {rememberShape, rememberedShapeOf, shapeFits} from '@/components/quiz/generationShape'
import {AI_WRITTEN_TYPES} from '@/components/quiz/aiWrittenTypes'

interface Category {
  id: number
  name: string
}

/**
 * What to generate: entries of a type, a count, the categories and the parts the questions are built of. The count
 * holds per category, so an entry with three categories writes three times as many questions. The parts start from
 * what this browser chose last for the type and are kept again once generation starts.
 */
const props = withDefaults(defineProps<{
  categories: Category[]
  generating: boolean
  failure: Failure | null
  /** The catalog's range of difficulty, which an entry can narrow. */
  catalogDifficulty?: DifficultyRange
}>(), { catalogDifficulty: () => NO_DIFFICULTY })

const emit = defineEmits<{
  generate: [entries: GenEntry[], userPrompt: string]
}>()

export interface GenEntry {
  quizQuestionType: QuizQuestionType
  count: number
  categoryIds: string[]
  shape: GenerationShape
  /** The part of the catalog's range the entry spreads over, open for the whole of it. */
  difficulty: DifficultyRange
}

const { t } = useI18n()

function newEntry(type: QuizQuestionType = QuizQuestionType.MULTIPLE_CHOICE): GenEntry {
  return { quizQuestionType: type, count: 5, categoryIds: [], shape: rememberedShapeOf(type), difficulty: NO_DIFFICULTY }
}

const genEntries = ref<GenEntry[]>([newEntry()])
const genUserPrompt = ref('')

const categoryOptions = computed(() => props.categories.map(category => ({ value: String(category.id), label: category.name })))

const ready = computed(() => genEntries.value.some(entry => entry.count > 0)
  && genEntries.value.every(entry => entry.count < 1 || shapeFits(entry.quizQuestionType, entry.shape)))

function changeType(entry: GenEntry, type: QuizQuestionType) {
  entry.quizQuestionType = type
  entry.shape = rememberedShapeOf(type)
}

function generate() {
  for (const entry of genEntries.value) rememberShape(entry.quizQuestionType, entry.shape)
  emit('generate', genEntries.value, genUserPrompt.value)
}
</script>

<template>
  <div class="space-y-3">
    <SubHeader>{{ t('quiz.ai.generateQuestions') }}</SubHeader>

    <div class="space-y-3">
      <div v-for="(entry, eIdx) in genEntries" :key="eIdx" class="space-y-2 p-3 rounded border border-bg-light-accent dark:border-bg-dark-accent" data-testid="generation-entry">
        <div class="flex flex-col sm:flex-row gap-2 items-start sm:items-end">
          <div class="flex-1 w-full">
            <FieldLabel hint class="mb-1">{{ t('quiz.questions.type') }}</FieldLabel>
            <SelectInput :model-value="entry.quizQuestionType" @update:model-value="(v: string | number | null | undefined) => changeType(entry, v as QuizQuestionType)">
              <option v-for="type in AI_WRITTEN_TYPES" :key="type" :value="type">{{ t(`quiz.questionTypes.${type}`) }}</option>
            </SelectInput>
          </div>
          <div class="w-20">
            <FieldLabel hint class="mb-1">{{ t('quiz.ai.count') }}</FieldLabel>
            <NumberInput v-model="entry.count" />
          </div>
          <div class="flex-1 w-full">
            <FieldLabel hint class="mb-1">{{ t('quiz.ai.entryCategories') }}</FieldLabel>
            <MultiSelectDropdown v-model="entry.categoryIds" :options="categoryOptions" :placeholder="t('quiz.ai.entryNoCategory')" searchable />
          </div>
          <DeleteButton v-if="genEntries.length > 1" @click="genEntries.splice(eIdx, 1)" />
        </div>
        <GenerationShapeFields v-model="entry.shape" :type="entry.quizQuestionType" />
        <EntryDifficultyFields v-model="entry.difficulty" :catalog-range="catalogDifficulty" />
      </div>
      <SecondaryButton :icon="['fas', 'plus']" @click="genEntries.push(newEntry())">
        {{ t('quiz.ai.addEntry') }}
      </SecondaryButton>
    </div>
    <div>
      <FieldLabel hint class="mb-1">{{ t('quiz.ai.userPrompt') }}</FieldLabel>
      <TextAreaInput v-model="genUserPrompt" :placeholder="t('quiz.ai.userPromptPlaceholder')" />
    </div>
    <FailureAlert :failure="props.failure"/>
    <div class="flex justify-end gap-3">
      <PrimaryButton :disabled="props.generating || !ready" data-testid="generation-start" @click="generate">
        <Spinner v-if="props.generating" size="sm" class="mr-1" />
        <font-awesome-icon v-else :icon="['fas', 'brain']" class="mr-1" />
        {{ props.generating ? t('quiz.ai.generating') : t('quiz.ai.generateQuestions') }}
      </PrimaryButton>
    </div>
  </div>
</template>
