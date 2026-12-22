/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import EmptyHint from '@/components/typography/EmptyHint.vue'
import MutedText from '@/components/typography/MutedText.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import AgentRunStatusBadge from '@/components/agent/AgentRunStatusBadge.vue'
import { agent } from '@/api'
import type { AgentRunResponse } from '@/api/generated/schema'
import { describeFailure, type Failure } from '@/util/failure'
import { formatDateTime } from '@/util/format'

/** The reader's latest runs of the AI agent, each opening its run page. */
const { t } = useI18n()
const runs = ref<AgentRunResponse[]>([])
const failure = ref<Failure | null>(null)

onMounted(async () => {
  try {
    runs.value = await agent.listRuns()
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
  }
})
</script>

<template>
  <div class="space-y-2">
    <SubHeader>{{ t('agent.runs.title') }}</SubHeader>
    <FailureAlert :failure="failure"/>
    <EmptyHint v-if="runs.length === 0 && !failure">{{ t('agent.runs.none') }}</EmptyHint>
    <ul class="space-y-1" data-testid="agent-run-list">
      <li v-for="run in runs" :key="run.id">
        <NuxtLink :to="{name: 'agent-run', params: {id: run.id}}" class="flex flex-wrap items-center gap-2">
          <AgentRunStatusBadge :status="run.status" />
          <span>{{ formatDateTime(run.startedAt) }}</span>
          <MutedText>{{ t(`agent.toolsets.${run.toolset}`) }}</MutedText>
        </NuxtLink>
      </li>
    </ul>
  </div>
</template>
