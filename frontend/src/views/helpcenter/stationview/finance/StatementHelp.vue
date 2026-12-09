/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import BulletList from '@/components/typography/BulletList.vue'
import {choiceOf} from '@/components/finance/statements'
import StatementActions from '@/views/stationview/finance/statementview/StatementActions.vue'
import StatementLineCard from '@/views/stationview/finance/statementview/StatementLineCard.vue'
import {SAMPLE_CATEGORIES, SAMPLE_STATEMENT_CLAIMS, SAMPLE_STATEMENT_LINES} from './sampleFinance'

/**
 * Reading a bank statement: which files are read and how a CSV file is recognised, why lines read before stay
 * out, what each suggestion means, and how confirming books everything at once. The samples sit in inert blocks.
 */
const {t} = useI18n()
const samples = SAMPLE_STATEMENT_LINES.map(view => ({view, choice: view.line.outcome === null ? choiceOf(view) : undefined}))
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeStatement.title')" :subtitle="t('helpCenter.financeStatement.subtitle')">
    <HelpSection :title="t('helpCenter.financeStatement.whatIs')">
      <p>{{ t('helpCenter.financeStatement.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeStatement.filesTitle')">
      <p>{{ t('helpCenter.financeStatement.filesText') }}</p>
      <p>{{ t('helpCenter.financeStatement.csvText') }}</p>
      <p>{{ t('helpCenter.financeStatement.knownText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeStatement.reviewTitle')">
      <p>{{ t('helpCenter.financeFunds.statementText') }}</p>
      <p>{{ t('helpCenter.financeStatement.reviewText') }}</p>
      <BulletList>
        <li>{{ t('helpCenter.financeStatement.payText') }}</li>
        <li>{{ t('helpCenter.financeStatement.duesText') }}</li>
        <li>{{ t('helpCenter.financeStatement.linkText') }}</li>
        <li>{{ t('helpCenter.financeStatement.bookText') }}</li>
        <li>{{ t('helpCenter.financeStatement.ignoreText') }}</li>
      </BulletList>
      <div inert class="space-y-3">
        <StatementLineCard v-for="sample in samples" :key="sample.view.line.id" :model-value="sample.choice" :view="sample.view"
                           :categories="SAMPLE_CATEGORIES" :claims="SAMPLE_STATEMENT_CLAIMS"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeStatement.confirmTitle')">
      <p>{{ t('helpCenter.financeStatement.confirmText') }}</p>
      <div inert>
        <StatementActions :account-id="1" account-href="/station/finance/accounts/1" :count="3" :running="false" discardable/>
      </div>
      <p>{{ t('helpCenter.financeStatement.discardText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeStatement.doneTitle')">
      <p>{{ t('helpCenter.financeStatement.doneText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeStatement.unmatchTitle')">
      <p>{{ t('helpCenter.financeStatement.unmatchText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeStatement.tip') }}</HelpTip>
  </HelpArticle>
</template>
