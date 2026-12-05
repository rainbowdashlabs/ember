/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import BudgetTree from '@/components/finance/BudgetTree.vue'
import {BudgetVisibility} from '@/api/generated/schema'
import {categoryTree} from '@/components/finance/categories'
import CategoryRow from '@/views/stationview/finance/setupview/CategoryRow.vue'
import FinanceSettingsCard from '@/views/stationview/finance/setupview/FinanceSettingsCard.vue'
import {SAMPLE_BUDGETS, SAMPLE_CATEGORIES, SAMPLE_GROUPS, SAMPLE_TAGS, SAMPLE_YEAR} from '../sampleFinance'

/**
 * The planning half of the finance setup: the categories as a tree, the finance settings, and the
 * budgets with their parts and the sums of those running. Every sample sits in an inert block, so
 * nothing in it can be pressed and nothing reaches the server.
 */
const {t} = useI18n()

const SETTINGS = {yearStartMonth: 1, currentYear: 2026, currentStart: '2026-01-01', currentEnd: '2027-01-01', budgetVisibility: BudgetVisibility.MEMBERS}
const tree = categoryTree(SAMPLE_CATEGORIES)

const choices = {groups: SAMPLE_GROUPS, tags: SAMPLE_TAGS, members: []}

/** The sample saves nothing: it sits in an inert block. */
function keepSample() {
  return undefined
}
</script>

<template>
  <HelpSection :title="t('helpCenter.financeSetup.categoriesTitle')">
    <p>{{ t('helpCenter.financeSetup.categoriesText') }}</p>
    <p>{{ t('helpCenter.financeSetup.directionText') }}</p>
    <p>{{ t('helpCenter.financeSetup.donationText') }}</p>
    <div inert class="space-y-2">
      <PrimaryButton :icon="['fas', 'plus']">{{ t('finance.setup.categories.create') }}</PrimaryButton>
      <CategoryRow v-for="node in tree" :key="node.category.id" :node="node"/>
    </div>
    <p>{{ t('helpCenter.financeSetup.categoryArchiveText') }}</p>
  </HelpSection>

  <HelpSection :title="t('helpCenter.financeSetup.settingsTitle')">
    <p>{{ t('helpCenter.financeSetup.yearStartText') }}</p>
    <p>{{ t('helpCenter.financeSetup.visibilityText') }}</p>
    <div inert>
      <FinanceSettingsCard :settings="SETTINGS" :on-saved="keepSample"/>
    </div>
  </HelpSection>

  <HelpSection :title="t('helpCenter.financeSetup.budgetTitle')">
    <p>{{ t('helpCenter.financeSetup.budgetText') }}</p>
    <p>{{ t('helpCenter.financeSetup.repeatText') }}</p>
    <p>{{ t('helpCenter.financeSetup.partsText') }}</p>
    <div inert class="space-y-4">
      <PrimaryButton :icon="['fas', 'plus']">{{ t('finance.budgets.create') }}</PrimaryButton>
      <BudgetTree :budgets="SAMPLE_BUDGETS" :categories="SAMPLE_CATEGORIES" :choices="choices" :year-label="String(SAMPLE_YEAR)"/>
    </div>
    <p>{{ t('helpCenter.financeSetup.reservedText') }}</p>
    <p>{{ t('helpCenter.financeSetup.ownersText') }}</p>
    <p>{{ t('helpCenter.financeSetup.totalsText') }}</p>
    <p>{{ t('helpCenter.financeSetup.deleteBudgetText') }}</p>
  </HelpSection>
</template>
