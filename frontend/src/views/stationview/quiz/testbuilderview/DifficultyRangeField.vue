/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useId } from 'vue'
import { useI18n } from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'

/**
 * The range of difficulty a test source draws from, as two small choices of level. Either may stay open; once one is
 * set, questions without a difficulty are no longer drawn. A lower bound above the upper one pulls the other along.
 */
const min = defineModel<number | null>('min', {required: true})
const max = defineModel<number | null>('max', {required: true})

const { t } = useI18n()
const id = useId()

const LEVELS = Array.from({length: 10}, (_, index) => index + 1)

function levelOf(value: string | number | null | undefined): number | null {
  return value ? Number(value) : null
}

function setMin(value: string | number | null | undefined) {
  min.value = levelOf(value)
  if (min.value !== null && max.value !== null && max.value < min.value) max.value = min.value
}

function setMax(value: string | number | null | undefined) {
  max.value = levelOf(value)
  if (min.value !== null && max.value !== null && min.value > max.value) min.value = max.value
}
</script>

<template>
  <div class="flex items-center gap-1 text-xs" data-testid="source-difficulty">
    <label :for="`${id}-min`" class="text-(--text-muted) whitespace-nowrap">{{ t('quiz.sections.difficulty') }}</label>
    <SelectInput :id="`${id}-min`" :model-value="String(min ?? '')" class="w-16" :aria-label="t('quiz.sections.minDifficulty')" data-testid="source-min-difficulty" @update:model-value="setMin">
      <option value="">{{ t('quiz.sections.anyLevel') }}</option>
      <option v-for="level in LEVELS" :key="level" :value="String(level)">{{ level }}</option>
    </SelectInput>
    <span aria-hidden="true">-</span>
    <SelectInput :model-value="String(max ?? '')" class="w-16" :aria-label="t('quiz.sections.maxDifficulty')" data-testid="source-max-difficulty" @update:model-value="setMax">
      <option value="">{{ t('quiz.sections.anyLevel') }}</option>
      <option v-for="level in LEVELS" :key="level" :value="String(level)">{{ level }}</option>
    </SelectInput>
  </div>
</template>
