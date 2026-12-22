/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import { useI18n } from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import HelpPermissionGuard from '@/components/helpcenter/HelpPermissionGuard.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AgentRunStatusBadge from '@/components/agent/AgentRunStatusBadge.vue'
import { AgentRunStatus, StationPermission } from '@/api/generated/schema'
import QuestionAgentFormSample from './questionagenthelp/QuestionAgentFormSample.vue'

/** How the question agent is started for a catalog: the topic or documents, the limits, and what leaves the station. */
const { t } = useI18n()

const sampleRuns = [
  {status: AgentRunStatus.RUNNING, started: '22.12.2026, 10:30'},
  {status: AgentRunStatus.FINISHED, started: '19.12.2026, 18:05'},
]
</script>

<template>
  <HelpArticle :title="t('helpCenter.questionAgent.title')" :subtitle="t('helpCenter.questionAgent.subtitle')">
    <HelpSection :title="t('helpCenter.questionAgent.whatIs')">
      <p>{{ t('helpCenter.questionAgent.whatIsText') }}</p>
      <p>{{ t('helpCenter.questionAgent.whatIsText2') }}</p>
    </HelpSection>

    <HelpPermissionGuard :permissions="[StationPermission.AI_AGENT_QUESTIONS]" :label="t('helpCenter.questionAgent.permissionLabel')">
      <HelpSection :title="t('helpCenter.questionAgent.howTo')">
        <p>{{ t('helpCenter.questionAgent.step1') }}</p>
        <p>{{ t('helpCenter.questionAgent.step2') }}</p>
        <p>{{ t('helpCenter.questionAgent.step3') }}</p>
        <p>{{ t('helpCenter.questionAgent.step4') }}</p>
      </HelpSection>

      <HelpSection :title="t('helpCenter.questionAgent.exampleTitle')">
        <QuestionAgentFormSample />
      </HelpSection>

      <HelpSection :title="t('agent.runs.title')">
        <p>{{ t('helpCenter.questionAgent.runsText') }}</p>
        <NeutralContainer>
          <ul class="space-y-1">
            <li v-for="run in sampleRuns" :key="run.status" class="flex flex-wrap items-center gap-2">
              <AgentRunStatusBadge :status="run.status" />
              <span>{{ run.started }}</span>
              <MutedText>{{ t('agent.toolsets.QUESTIONS') }}</MutedText>
            </li>
          </ul>
        </NeutralContainer>
      </HelpSection>

      <HelpSection :title="t('helpCenter.questionAgent.limitsTitle')">
        <p>{{ t('helpCenter.questionAgent.limitsText') }}</p>
      </HelpSection>
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.questionAgent.dataTitle')">
      <p>{{ t('helpCenter.questionAgent.dataText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.questionAgent.tip') }}</HelpTip>
  </HelpArticle>
</template>
