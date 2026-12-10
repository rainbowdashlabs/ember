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
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import BudgetPlan from '@/components/finance/BudgetPlan.vue'
import BudgetTree from '@/components/finance/BudgetTree.vue'
import BudgetDeviationTable from '@/components/finance/BudgetDeviationTable.vue'
import {SAMPLE_BUDGETS, SAMPLE_CATEGORIES, SAMPLE_GROUPS, SAMPLE_OWNER_BUDGETS, SAMPLE_SETUPS, SAMPLE_TAGS, SAMPLE_YEAR} from './sampleFinance'
import {NO_REACH} from '@/components/finance/reach'

/**
 * The budget plan of a financial year: which budgets it shows and why, how a row, its spending, income and
 * balance, its use, its parts and the sums read, how an owner works on the budget they own, and how the finance
 * managers keep the plan and start a year from the one before. The samples show the plan as an owner and as a
 * finance manager sees it and sit in inert blocks; a third sets the plan against what actually happened.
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
      <p>{{ t('helpCenter.financeFunds.budgetText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.cardText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.usageText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.orderedText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.usageIncomeText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.usageHiddenText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.totalsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeBudgets.deviationTitle')">
      <p>{{ t('helpCenter.financeBudgets.deviationText') }}</p>
      <div inert>
        <BudgetDeviationTable :budgets="SAMPLE_BUDGETS" :categories="SAMPLE_CATEGORIES" :year-label="String(SAMPLE_YEAR)"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeBudgets.ownersTitle')">
      <p>{{ t('helpCenter.financeBudgets.ownersText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.ownersLimitText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeBudgets.eventTitle')">
      <p>{{ t('helpCenter.financeBudgets.eventText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.eventCategoryText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeBudgets.managersTitle')">
      <p>{{ t('helpCenter.financeBudgets.managersText') }}</p>
      <div inert class="space-y-4">
        <PrimaryButton :icon="['fas', 'plus']">{{ t('finance.budgets.create') }}</PrimaryButton>
        <BudgetTree :budgets="SAMPLE_BUDGETS" :categories="SAMPLE_CATEGORIES" :choices="choices" :year-label="String(SAMPLE_YEAR)"/>
      </div>
      <p>{{ t('helpCenter.financeBudgets.partsText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.ownersManagedText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.giveText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.copyText') }}</p>
      <p>{{ t('helpCenter.financeBudgets.deleteText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeBudgets.exampleTitle')">
      <div inert>
        <BudgetPlan :budgets="SAMPLE_OWNER_BUDGETS" :reach="NO_REACH" :categories="SAMPLE_CATEGORIES" :accounts="accounts" :choices="choices"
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
