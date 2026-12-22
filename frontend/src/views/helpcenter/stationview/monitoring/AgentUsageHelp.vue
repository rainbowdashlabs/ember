/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpList from '@/components/helpcenter/HelpList.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import AgentUsageChart from '@/views/stationview/monitoring/agentusageview/AgentUsageChart.vue'

/** What the agent usage page in Monitoring shows: runs and tokens per month, and per member and kind of task. */
const {t} = useI18n()

const sampleMonths = [
  {month: '2026-10-01', runs: 4, inputTokens: 52000, outputTokens: 9000},
  {month: '2026-11-01', runs: 9, inputTokens: 118000, outputTokens: 21000},
  {month: '2026-12-01', runs: 6, inputTokens: 74000, outputTokens: 15000},
]
</script>

<template>
  <HelpArticle :title="t('helpCenter.agentUsage.title')" :subtitle="t('helpCenter.agentUsage.subtitle')">
    <HelpSection :title="t('helpCenter.agentUsage.whatIs')">
      <p>{{ t('helpCenter.agentUsage.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.agentUsage.chartTitle')">
      <p>{{ t('helpCenter.agentUsage.chartText') }}</p>
      <NeutralContainer>
        <AgentUsageChart :months="sampleMonths"/>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.agentUsage.tableTitle')">
      <p>{{ t('helpCenter.agentUsage.tableText') }}</p>
      <HelpList :items="[
        t('helpCenter.agentUsage.columnMember'),
        t('helpCenter.agentUsage.columnTask'),
        t('helpCenter.agentUsage.columnTokens'),
      ]"/>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.agentUsage.tip') }}</HelpTip>
  </HelpArticle>
</template>
