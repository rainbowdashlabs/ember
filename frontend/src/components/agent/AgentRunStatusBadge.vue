/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import { AgentRunStatus } from '@/api/generated/schema'

/** Where a run of the AI agent stands, as a badge coloured by whether it went well. */
const props = defineProps<{
  status: AgentRunStatus
}>()

const { t } = useI18n()

const badge = computed(() => {
  switch (props.status) {
    case AgentRunStatus.RUNNING: return InfoBadge
    case AgentRunStatus.FINISHED: return SuccessBadge
    case AgentRunStatus.FAILED:
    case AgentRunStatus.BROKEN_OFF: return ErrorBadge
    default: return SecondaryBadge
  }
})
</script>

<template>
  <component :is="badge" data-testid="agent-run-status">{{ t(`agent.status.${status}`) }}</component>
</template>
