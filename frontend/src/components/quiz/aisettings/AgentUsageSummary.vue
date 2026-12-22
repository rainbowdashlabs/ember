/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import EmptyHint from '@/components/typography/EmptyHint.vue'
import TableHeaderCell from '@/components/typography/TableHeaderCell.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import { agent } from '@/api'
import type { AgentUsageMonth } from '@/api/generated/schema'
import { describeFailure, type Failure } from '@/util/failure'
import { monthName } from '@/util/format'
import { activeLocale } from '@/util/locale'

/**
 * What the AI agent used at the station per month: its runs and the tokens sent to and written by the models, the
 * figures the providers bill by. Below it the note that the agent sends wiki content, partner shares included, to
 * the chosen provider.
 */
const { t } = useI18n()
const months = ref<AgentUsageMonth[]>([])
const loaded = ref(false)
const failure = ref<Failure | null>(null)

onMounted(async () => {
  try {
    months.value = await agent.getUsage()
    loaded.value = true
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
  }
})

function monthOf(day: string): string {
  const [year, month] = day.split('-')
  return `${monthName(Number(month))} ${year}`
}

function count(value: number): string {
  return new Intl.NumberFormat(activeLocale()).format(value)
}
</script>

<template>
  <div class="space-y-2" data-testid="agent-usage">
    <FieldLabel>{{ t('agent.usage.title') }}</FieldLabel>
    <FailureAlert :failure="failure"/>
    <EmptyHint v-if="loaded && months.length === 0">{{ t('agent.usage.none') }}</EmptyHint>
    <table v-if="months.length > 0" class="w-full text-sm">
      <thead>
        <tr>
          <TableHeaderCell>{{ t('agent.usage.month') }}</TableHeaderCell>
          <TableHeaderCell>{{ t('agent.usage.runs') }}</TableHeaderCell>
          <TableHeaderCell>{{ t('agent.usage.inputTokens') }}</TableHeaderCell>
          <TableHeaderCell>{{ t('agent.usage.outputTokens') }}</TableHeaderCell>
        </tr>
      </thead>
      <tbody>
        <tr v-for="month in months" :key="month.month">
          <td>{{ monthOf(month.month) }}</td>
          <td>{{ count(month.runs) }}</td>
          <td>{{ count(month.inputTokens) }}</td>
          <td>{{ count(month.outputTokens) }}</td>
        </tr>
      </tbody>
    </table>
    <FieldHint>{{ t('agent.usage.dataHint') }}</FieldHint>
  </div>
</template>
