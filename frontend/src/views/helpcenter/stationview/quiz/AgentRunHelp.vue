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
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import AgentRunHeader from '@/views/stationview/agent/agentrunview/AgentRunHeader.vue'
import AgentStepTimeline from '@/views/stationview/agent/agentrunview/AgentStepTimeline.vue'
import GenerationReviewPanel from '@/views/stationview/quiz/cataloggenerateview/GenerationReviewPanel.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import Alert from '@/components/feedback/Alert.vue'
import {
  AgentLimit,
  AgentRunStatus,
  AgentStepKind,
  AgentToolset,
  AiVendor,
  QuizQuestionType,
  AgentActionState,
  type AgentActionResponse,
  type AgentRunResponse,
  type AgentStepResponse,
} from '@/api/generated/schema'
import type { GenPreview } from '@/views/stationview/quiz/cataloggenerateview/GenerationReviewPanel.vue'
import AgentActionCard from '@/views/stationview/agent/agentrunview/AgentActionCard.vue'

/**
 * How a run of the agent reads: its state, the steps it took, the limits, the proposals with their sources, and the
 * changes it asks for to confirm.
 */
const { t } = useI18n()

const sampleAction: AgentActionResponse = {
  position: 4,
  tool: 'wiki_draft_article',
  payload: {
    title: t('helpCenter.wikiAgent.sampleTitle'),
    markdown: t('helpCenter.wikiAgent.sampleMarkdown'),
    folderId: null,
    fileId: null,
    sources: [],
  },
  state: AgentActionState.PENDING,
  result: null,
  decidedAt: null,
}

const sampleRun: AgentRunResponse = {
  id: 1, toolset: AgentToolset.QUESTIONS, status: AgentRunStatus.RUNNING, limits: [], summary: '',
  vendor: AiVendor.CLAUDE, model: 'claude-sonnet', inputTokens: 18400, outputTokens: 2100,
  startedAt: '2026-12-22T09:30:00Z', finishedAt: null,
}

const cutShortRun: AgentRunResponse = {
  ...sampleRun, status: AgentRunStatus.CUT_SHORT, limits: [AgentLimit.READING],
  summary: t('helpCenter.agentRun.sampleSummary'),
}

const sampleSteps: AgentStepResponse[] = [
  {position: 1, kind: AgentStepKind.TOOL_RESULT, tool: 'wiki_search', createdAt: '', details: {query: t('helpCenter.agentRun.sampleQuery'), hits: 6}},
  {position: 2, kind: AgentStepKind.TOOL_RESULT, tool: 'wiki_read', createdAt: '', details: {title: t('helpCenter.agentRun.sampleDocument'), from: 0, to: 12000, total: 31000}},
  {position: 3, kind: AgentStepKind.PROPOSAL, tool: 'propose_question', createdAt: '', details: {title: t('helpCenter.agentRun.sampleQuestion')}},
  {position: 4, kind: AgentStepKind.ERROR, tool: 'propose_question', createdAt: '', details: {}},
]

const samplePreview: GenPreview = {
  title: t('helpCenter.agentRun.sampleQuestion'),
  config: '{"correctAnswer":false}',
  quizQuestionType: QuizQuestionType.TRUE_FALSE,
  categoryId: null,
  shape: null,
  difficulty: 4,
  accepted: true,
  sources: [{
    fileId: 1, partnerStationUid: null, partnerFileId: null, title: t('helpCenter.agentRun.sampleDocument'),
    version: 7, stationName: null, excerpt: t('helpCenter.agentRun.sampleExcerpt'),
  }],
}
</script>

<template>
  <HelpArticle :title="t('helpCenter.agentRun.title')" :subtitle="t('helpCenter.agentRun.subtitle')">
    <HelpSection :title="t('helpCenter.agentRun.whatIs')">
      <p>{{ t('helpCenter.agentRun.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.agentRun.stepsTitle')">
      <p>{{ t('helpCenter.agentRun.stepsText') }}</p>
      <NeutralContainer class="space-y-4">
        <AgentRunHeader :run="sampleRun" :stopping="false" />
        <SubHeader>{{ t('agent.run.steps') }}</SubHeader>
        <AgentStepTimeline :steps="sampleSteps" />
      </NeutralContainer>
      <p>{{ t('helpCenter.agentRun.stopText') }}</p>
      <p>{{ t('helpCenter.agentRun.tokensText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.agentRun.endTitle')">
      <p>{{ t('helpCenter.agentRun.endText') }}</p>
      <NeutralContainer>
        <AgentRunHeader :run="cutShortRun" :stopping="false" />
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.agentRun.reviewTitle')">
      <p>{{ t('helpCenter.agentRun.reviewText') }}</p>
      <p>{{ t('helpCenter.agentRun.sourcesText') }}</p>
      <NeutralContainer class="space-y-2">
        <SubHeader>{{ t('agent.review.title') }}</SubHeader>
        <GenerationReviewPanel
          :previews="[samplePreview]"
          :generating="false"
          :regenerating-index="null"
          :progress-total="1"
          :failure="null"
          :regeneratable="false"
        />
      </NeutralContainer>
      <p>{{ t('helpCenter.agentRun.noSavingText') }}</p>
      <Alert variant="info">{{ t('agent.review.noSaving') }}</Alert>
    </HelpSection>

    <HelpSection :title="t('helpCenter.agentRun.actionsTitle')">
      <p>{{ t('helpCenter.agentRun.actionsText') }}</p>
      <p>{{ t('helpCenter.agentRun.actionsText2') }}</p>
      <AgentActionCard :action="sampleAction" :busy="false" />
    </HelpSection>

    <HelpTip>{{ t('helpCenter.agentRun.tip') }}</HelpTip>
  </HelpArticle>
</template>
