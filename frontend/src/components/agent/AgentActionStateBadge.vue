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
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import { AgentActionState } from '@/api/generated/schema'

/** Where a change the AI agent asked for stands: waiting, carried out or turned down. */
const props = defineProps<{
  state: AgentActionState
}>()

const { t } = useI18n()

const badge = computed(() => {
  switch (props.state) {
    case AgentActionState.PENDING: return InfoBadge
    case AgentActionState.CONFIRMED: return SuccessBadge
    default: return SecondaryBadge
  }
})
</script>

<template>
  <component :is="badge" data-testid="agent-action-state">{{ t(`agent.actions.states.${state}`) }}</component>
</template>
