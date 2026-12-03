/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import type {PaperSheetSummary} from '@/api/generated/schema'
import EmptyState from '@/components/feedback/EmptyState.vue'
import RecordTable from '@/components/table/RecordTable.vue'
import type {DataTableApi} from '@/composables/useDataTable'
import PaperSheetActions from './PaperSheetActions.vue'
import PaperSheetStateBadge from './PaperSheetStateBadge.vue'
import {stateOf} from './paperSheetColumns'

/** The printed sheets of a test as a table, each with its state and what can be done with it. */
defineProps<{
  table: DataTableApi<PaperSheetSummary>
  testId: number
  canConfigure: boolean
}>()

const emit = defineEmits<{
  void: [sheet: PaperSheetSummary]
}>()

const {t} = useI18n()
</script>

<template>
  <RecordTable :table="table" test-id="paper-sheets" row-test-id="paper-sheet">
    <template #cell-code="{text}">
      <span class="font-mono">{{ text }}</span>
    </template>
    <template #cell-state="{row}">
      <PaperSheetStateBadge :state="stateOf(row)"/>
    </template>
    <template #actions="{row}">
      <PaperSheetActions :sheet="row" :test-id="testId" :can-configure="canConfigure" @void="emit('void', $event)"/>
    </template>
    <template #empty>
      <EmptyState compact>{{ t('quiz.paperSheets.empty') }}</EmptyState>
    </template>
  </RecordTable>
</template>
