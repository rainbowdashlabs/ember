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
import { NO_DIFFICULTY, levelsOf } from '@/components/quiz/difficultyRange'

/**
 * Narrows the levels one generation entry spreads its questions over to a part of the catalog's range, such as its
 * easy end. Left at the catalog's range, nothing is narrowed and the entry sends no range of its own.
 */
const range = defineModel<DifficultyRange>({ required: true })

const props = defineProps<{
  /** The catalog's range, the only levels offered. */
  catalogRange: DifficultyRange
}>()

const { t } = useI18n()

const levels = computed(() => levelsOf(props.catalogRange))
const min = computed(() => range.value.min ?? props.catalogRange.min)
const max = computed(() => range.value.max ?? props.catalogRange.max)

function choose(from: number, to: number) {
  const whole = from === props.catalogRange.min && to === props.catalogRange.max
  range.value = whole ? NO_DIFFICULTY : { min: from, max: to }
}

const from = computed<string>({
  get: () => String(min.value ?? ''),
  set: value => {
    const chosen = Number(value)
    choose(chosen, Math.max(chosen, max.value ?? chosen))
  },
})

const to = computed<string>({
  get: () => String(max.value ?? ''),
  set: value => choose(min.value ?? Number(value), Number(value)),
})
</script>

<template>
  <div v-if="levels.length > 1" class="flex flex-wrap items-end gap-2" data-testid="entry-difficulty">
    <FieldLabel hint>
      {{ t('quiz.ai.entryDifficultyFrom') }}
      <SelectInput v-model="from" class="w-24" data-testid="entry-difficulty-from">
        <option v-for="level in levels" :key="level" :value="String(level)">{{ level }}</option>
      </SelectInput>
    </FieldLabel>
    <FieldLabel hint>
      {{ t('quiz.ai.entryDifficultyTo') }}
      <SelectInput v-model="to" class="w-24" data-testid="entry-difficulty-to">
        <option v-for="level in levels.filter(level => level >= (min ?? 0))" :key="level" :value="String(level)">{{ level }}</option>
      </SelectInput>
    </FieldLabel>
  </div>
</template>
