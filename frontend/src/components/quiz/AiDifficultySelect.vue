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

/**
 * Picks how hard questions are meant to be, from 1 (close to general knowledge) to 10 (an expert with five
 * years of experience), or no difficulty at all. Each level shows its number and its short name.
 */
const difficulty = defineModel<number | null>({ required: true })

defineProps<{
  disabled?: boolean
  /** The label above the choice, the catalog's wording when not given. */
  label?: string
  /** The hint below the choice, the catalog's when not given. */
  hint?: string
}>()

const { t } = useI18n()

const selected = computed<string>({
  get: () => (difficulty.value == null ? '' : String(difficulty.value)),
  set: value => {
    difficulty.value = value === '' ? null : Number(value)
  },
})
</script>

<template>
  <FieldLabel>
    {{ label ?? t('quiz.difficulty.label') }}
    <SelectInput v-model="selected" :disabled="disabled" class="w-full" data-testid="ai-difficulty-select">
      <option value="">{{ t('quiz.difficulty.none') }}</option>
      <option v-for="level in DIFFICULTY_LEVELS" :key="level" :value="String(level)">
        {{ level }} - {{ t(`quiz.difficulty.levels.${level}`) }}
      </option>
    </SelectInput>
  </FieldLabel>
  <p class="text-xs text-(--text-muted)">{{ hint ?? t('quiz.difficulty.hint') }}</p>
</template>
