/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import type {NumberOption} from './paperEntry'

/**
 * Picks the number written on paper from the numbers the sheet printed, or nothing for a blank that
 * was left empty.
 */
defineProps<{
  id: string
  options: NumberOption[]
}>()

const model = defineModel<number | null>({required: true})

const {t} = useI18n()

function onChange(value: string | number | null | undefined) {
  model.value = typeof value === 'number' ? value : null
}
</script>

<template>
  <SelectInput :id="id" :model-value="model" class="w-full sm:w-auto" @update:model-value="onChange">
    <option :value="null">{{ t('quiz.paperEntry.nothingWritten') }}</option>
    <option v-for="option in options" :key="option.value" :value="option.value">{{ option.label }}</option>
  </SelectInput>
</template>
