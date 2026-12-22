/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import EmptyHint from '@/components/typography/EmptyHint.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import RecordTable from '@/components/table/RecordTable.vue'
import { agent } from '@/api'
import type { AgentUsage } from '@/api/generated/schema'
import { useSession } from '@/composables/useSession'
import { useDataTable } from '@/composables/useDataTable'
import { describeFailure, type Failure } from '@/util/failure'
import AgentUsageChart from './agentusageview/AgentUsageChart.vue'
import { memberTotals, monthTotals } from './agentusageview/agentUsage'
import { usageColumns } from './agentusageview/usageColumns'

/**
 * What the AI agent used at the organisation in the last twelve months: runs and tokens per month as a chart, and per
 * member and kind of task as a table. The AI providers charge by tokens, so this is what the agent costs and where it
 * comes from. A member who was deleted keeps their share under a placeholder name.
 */
const { t } = useI18n()
const { loaded } = useSession()

const rows = ref<AgentUsage[]>([])
const loading = ref(true)
const failure = ref<Failure | null>(null)

const months = computed(() => monthTotals(rows.value))
const totals = computed(() => memberTotals(rows.value))

const table = useDataTable({
  id: 'agent-usage',
  rows: totals,
  columns: computed(() => usageColumns(t)),
  rowKey: total => total.key,
  sort: { key: 'inputTokens', direction: 'desc' },
})

async function load() {
  loading.value = true
  failure.value = null
  try {
    rows.value = await agent.getUsage()
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
  } finally {
    loading.value = false
  }
}

watch(loaded, isLoaded => {
  if (isLoaded) load()
}, { immediate: true })
</script>

<template>
  <ViewContent :title="t('pages.station-agent-usage.title')" :subtitle="t('pages.station-agent-usage.subtitle')">
    <div class="space-y-6">
      <Alert variant="info">{{ t('agent.usage.dataHint') }}</Alert>
      <Spinner v-if="loading" size="lg" />
      <FailureAlert :failure="failure" />
      <EmptyHint v-if="!loading && !failure && rows.length === 0">{{ t('agent.usage.none') }}</EmptyHint>
      <template v-if="rows.length > 0">
        <SectionHeader>{{ t('agent.usage.perMonth') }}</SectionHeader>
        <NeutralContainer>
          <AgentUsageChart :months="months" />
        </NeutralContainer>
        <SectionHeader>{{ t('agent.usage.perMember') }}</SectionHeader>
        <RecordTable :table="table" test-id="agent-usage-table" />
      </template>
    </div>
  </ViewContent>
</template>
