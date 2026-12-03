/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import type {PracticalRun} from '@/api/generated/schema'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {formatDate} from '@/util/format'

/** Picks the protocol run that is a test's practical part, or none. Each run shows its protocol and date. */
defineProps<{
  id: string
  runs: PracticalRun[]
}>()

const runId = defineModel<number | null>({required: true})

const {t} = useI18n()

function labelOf(run: PracticalRun): string {
  const label = t('quiz.practical.runOption', {run: run.name, protocol: run.protocol, date: formatDate(run.date)})
  return run.open ? label : t('quiz.practical.runClosedOption', {label})
}

function onChange(value: string | number | null | undefined) {
  runId.value = typeof value === 'number' ? value : null
}
</script>

<template>
  <SelectInput :id="id" :model-value="runId" class="w-full" @update:model-value="onChange">
    <option :value="null">{{ t('quiz.practical.noRun') }}</option>
    <option v-for="run in runs" :key="run.id" :value="run.id">{{ labelOf(run) }}</option>
  </SelectInput>
</template>
