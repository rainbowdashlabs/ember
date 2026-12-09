/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import { DIFFICULTY_LEVELS } from './aiDifficulty'
import { hasDifficulty, levelsOf } from './difficultyRange'
import { useQuizCatalogDifficulty } from './quizCatalogScope'

/**
 * The optional level a question is written at again: empty keeps each question's own level, otherwise one level of
 * the catalog's range, or of the whole scale for a catalog without one.
 */
const level = defineModel<number | null>({ required: true })

const { t } = useI18n()

const catalogRange = useQuizCatalogDifficulty()
const levels = computed(() => (hasDifficulty(catalogRange.value) ? levelsOf(catalogRange.value) : [...DIFFICULTY_LEVELS]))

const selected = computed<string>({
  get: () => (level.value == null ? '' : String(level.value)),
  set: value => {
    level.value = value === '' ? null : Number(value)
  },
})
</script>

<template>
  <FieldLabel hint>
    {{ t('quiz.regenerate.targetDifficulty') }}
    <SelectInput v-model="selected" class="w-full" data-testid="regenerate-target-difficulty">
      <option value="">{{ t('quiz.regenerate.keepDifficulty') }}</option>
      <option v-for="option in levels" :key="option" :value="String(option)">
        {{ option }} - {{ t(`quiz.difficulty.levels.${option}`) }}
      </option>
    </SelectInput>
  </FieldLabel>
</template>
