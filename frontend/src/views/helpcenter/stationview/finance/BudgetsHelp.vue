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
import BudgetPlan from '@/components/finance/BudgetPlan.vue'
import {SAMPLE_CATEGORIES, SAMPLE_GROUPS, SAMPLE_OWNER_BUDGETS, SAMPLE_SETUPS, SAMPLE_TAGS, SAMPLE_YEAR} from './sampleFinance'

/**
 * The members' budget plan: which budgets it shows and why, how a row, its use, its parts and the sums read,
 * and how an owner works on the budget they own. The sample shows the plan as an owner sees it and sits
 * in an inert block.
 */
const {t} = useI18n()

const choices = {groups: SAMPLE_GROUPS, tags: SAMPLE_TAGS, members: []}
const accounts = SAMPLE_SETUPS.map(setup => setup.account)

/** The sample changes nothing: it sits in an inert block. */
function keepSample() {
  return undefined
}
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeBudgets.title')" :subtitle="t('helpCenter.financeBudgets.subtitle')">
    <HelpSection :title="t('helpCenter.financeBudgets.whatIs')">
      <p>{{ t('helpCenter.financeBudgets.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.whoText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeBudgets.howTo')">
      <p>{{ t('helpCenter.financeBudgets.cardText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.usageText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.usageIncomeText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.usageHiddenText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.totalsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeBudgets.ownersTitle')">
      <p>{{ t('helpCenter.financeBudgets.ownersText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.ownersLimitText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeBudgets.exampleTitle')">
      <div inert>
        <BudgetPlan :budgets="SAMPLE_OWNER_BUDGETS" :categories="SAMPLE_CATEGORIES" :accounts="accounts" :choices="choices"
                    :year="SAMPLE_YEAR" :year-label="String(SAMPLE_YEAR)" owned-first :on-changed="keepSample"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeBudgets.partnersTitle')">
      <p>{{ t('helpCenter.financeBudgets.partnersText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.givenText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeBudgets.tip') }}</HelpTip>
  </HelpArticle>
</template>
