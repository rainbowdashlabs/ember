/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import ErrorButton from '@/components/button/ErrorButton.vue'
import Alert from '@/components/feedback/Alert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import AgentRunStatusBadge from '@/components/agent/AgentRunStatusBadge.vue'
import { AgentRunStatus, type AgentRunResponse } from '@/api/generated/schema'
import { formatDateTime } from '@/util/format'

/**
 * Where a run stands: its status with a way to stop it while it goes on, when it started, which model it talked to
 * and what it used, the limits it reached, and the agent's own summary at the end.
 */
defineProps<{
  run: AgentRunResponse
  stopping: boolean
}>()

const emit = defineEmits<{
  stop: []
}>()

const { t } = useI18n()
</script>

<template>
  <div class="space-y-3">
    <div class="flex flex-wrap items-center gap-3">
      <AgentRunStatusBadge :status="run.status" />
      <Spinner v-if="run.status === AgentRunStatus.RUNNING" size="sm" />
      <MutedText>{{ formatDateTime(run.startedAt) }}</MutedText>
      <MutedText>{{ run.model }}</MutedText>
      <MutedText data-testid="agent-run-tokens">{{ t('agent.run.tokens', {input: run.inputTokens, output: run.outputTokens}) }}</MutedText>
      <ErrorButton
        v-if="run.status === AgentRunStatus.RUNNING"
        :icon="['fas', 'ban']"
        :disabled="stopping"
        data-testid="agent-run-stop"
        @click="emit('stop')"
      >
        {{ t('agent.run.stop') }}
      </ErrorButton>
    </div>
    <Alert v-if="run.limits.length > 0" variant="info" data-testid="agent-run-limits">
      {{ t('agent.run.limitsReached', {limits: run.limits.map(limit => t(`agent.limits.${limit}`)).join(', ')}) }}
    </Alert>
    <Alert v-if="run.summary" variant="success" data-testid="agent-run-summary">{{ run.summary }}</Alert>
  </div>
</template>
