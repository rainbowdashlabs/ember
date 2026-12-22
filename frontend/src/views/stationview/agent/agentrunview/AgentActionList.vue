/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import { agent } from '@/api'
import type { AgentActionResponse } from '@/api/generated/schema'
import { describeFailure, type Failure } from '@/util/failure'
import AgentActionCard from './AgentActionCard.vue'

/**
 * The changes a run asked for, each waiting for the member to confirm or reject it. A decision goes to the server
 * at once and the change is shown as it now stands; a refused confirmation leaves the change waiting with the reason.
 */
const props = defineProps<{
  runId: number
  actions: AgentActionResponse[]
  /** Takes the change as it stands after a decision, so the page holds it until its next poll. */
  onDecided: (action: AgentActionResponse) => void
}>()

const { t } = useI18n()
const deciding = ref<number | null>(null)
const failure = ref<Failure | null>(null)

async function decide(position: number, call: () => Promise<AgentActionResponse>) {
  deciding.value = position
  failure.value = null
  try {
    props.onDecided(await call())
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
  } finally {
    deciding.value = null
  }
}

function confirm(position: number, payload: unknown) {
  return decide(position, () => agent.confirmAction(props.runId, position, payload))
}

function reject(position: number) {
  return decide(position, () => agent.rejectAction(props.runId, position))
}
</script>

<template>
  <div class="space-y-2">
    <SubHeader>{{ t('agent.actions.title') }}</SubHeader>
    <Alert variant="info">{{ t('agent.actions.hint') }}</Alert>
    <FailureAlert :failure="failure" />
    <AgentActionCard
      v-for="action in actions"
      :key="action.position"
      :action="action"
      :busy="deciding != null"
      @confirm="payload => confirm(action.position, payload)"
      @reject="reject(action.position)"
    />
  </div>
</template>
