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
import type { DifficultyRange } from '@/api/generated/schema'
import { DIFFICULTY_LEVELS } from './aiDifficulty'
import { NO_DIFFICULTY } from './difficultyRange'

/**
 * Picks the range of difficulty a catalog's questions are meant to lie in: an easiest and a hardest level from 1
 * (close to general knowledge) to 10 (an expert with five years of experience), or none. Choosing the easiest level
 * alone makes it the hardest as well, and the hardest never drops below the easiest.
 */
const range = defineModel<DifficultyRange>({ required: true })

defineProps<{
  disabled?: boolean
}>()

const { t } = useI18n()

const from = computed<string>({
  get: () => (range.value.min == null ? '' : String(range.value.min)),
  set: value => {
    if (value === '') {
      range.value = NO_DIFFICULTY
      return
    }
    const min = Number(value)
    const max = range.value.max == null || range.value.max < min ? min : range.value.max
    range.value = { min, max }
  },
})

const to = computed<string>({
  get: () => (range.value.max == null ? '' : String(range.value.max)),
  set: value => {
    if (range.value.min == null) return
    range.value = { min: range.value.min, max: value === '' ? range.value.min : Number(value) }
  },
})

const upperLevels = computed(() => DIFFICULTY_LEVELS.filter(level => range.value.min == null || level >= range.value.min))
</script>

<template>
  <p class="text-sm font-medium">{{ t('quiz.difficulty.label') }}</p>
  <div class="grid gap-2 sm:grid-cols-2">
    <FieldLabel>
      {{ t('quiz.difficulty.from') }}
      <SelectInput v-model="from" :disabled="disabled" class="w-full" data-testid="ai-difficulty-from">
        <option value="">{{ t('quiz.difficulty.none') }}</option>
        <option v-for="level in DIFFICULTY_LEVELS" :key="level" :value="String(level)">
          {{ level }} - {{ t(`quiz.difficulty.levels.${level}`) }}
        </option>
      </SelectInput>
    </FieldLabel>
    <FieldLabel>
      {{ t('quiz.difficulty.to') }}
      <SelectInput v-model="to" :disabled="disabled || range.min == null" class="w-full" data-testid="ai-difficulty-to">
        <option v-for="level in upperLevels" :key="level" :value="String(level)">
          {{ level }} - {{ t(`quiz.difficulty.levels.${level}`) }}
        </option>
      </SelectInput>
    </FieldLabel>
  </div>
  <p class="text-xs text-(--text-muted)">{{ t('quiz.difficulty.hint') }} {{ t('quiz.difficulty.rangeHint') }}</p>
</template>
