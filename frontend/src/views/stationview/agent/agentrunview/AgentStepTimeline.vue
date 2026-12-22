/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import AppIcon from '@/components/display/AppIcon.vue'
import type { AgentStepResponse } from '@/api/generated/schema'
import { stepLine, type StepLine } from './agentSteps'

/** What the agent did, step by step, as a timeline that grows while the run goes on. */
const props = defineProps<{
  steps: readonly AgentStepResponse[]
}>()

const { t } = useI18n()

const ICONS: Readonly<Record<StepLine['tone'], [string, string]>> = {
  work: ['fas', 'gear'],
  proposal: ['fas', 'lightbulb'],
  failure: ['fas', 'triangle-exclamation'],
  thought: ['fas', 'comment'],
}

const lines = computed(() => props.steps.flatMap(step => {
  const line = stepLine(step)
  return line ? [{position: step.position, line}] : []
}))
</script>

<template>
  <ol class="space-y-2" data-testid="agent-timeline">
    <li v-for="entry in lines" :key="entry.position" class="flex items-start gap-2 text-sm" :data-tone="entry.line.tone">
      <AppIcon
        :icon="ICONS[entry.line.tone]"
        class="mt-0.5 shrink-0"
        :class="{
          'text-error': entry.line.tone === 'failure',
          'text-success': entry.line.tone === 'proposal',
          'text-(--text-muted)': entry.line.tone === 'work' || entry.line.tone === 'thought',
        }"
        aria-hidden="true"
      />
      <span :class="{'italic text-(--text-muted)': entry.line.tone === 'thought'}">{{ t(entry.line.key, entry.line.params) }}</span>
    </li>
  </ol>
</template>
