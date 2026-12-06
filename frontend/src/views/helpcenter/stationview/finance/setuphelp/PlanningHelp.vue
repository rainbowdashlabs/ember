/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import {BudgetVisibility} from '@/api/generated/schema'
import {categoryTree} from '@/components/finance/categories'
import CategoryRow from '@/views/stationview/finance/setupview/CategoryRow.vue'
import FinanceSettingsCard from '@/views/stationview/finance/setupview/FinanceSettingsCard.vue'
import {SAMPLE_ADDRESS_FIELDS, SAMPLE_CATEGORIES} from '../sampleFinance'

/**
 * The planning half of the finance setup: the categories as a tree and the finance settings with the address fields
 * of self-drawn donation receipts, which point to the budget plan, where the budgets themselves are kept. Every
 * sample sits in an inert block, so nothing in it can be pressed and nothing reaches the server.
 */
const {t} = useI18n()

const SETTINGS = {yearStartMonth: 1, currentYear: 2026, currentStart: '2026-01-01', currentEnd: '2027-01-01', budgetVisibility: BudgetVisibility.MEMBERS, addressFieldIds: [1, 2]}
const tree = categoryTree(SAMPLE_CATEGORIES)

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
    <p>{{ t('helpCenter.financeSetup.receiptKindText') }}</p>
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
      <FinanceSettingsCard :settings="SETTINGS" :text-fields="SAMPLE_ADDRESS_FIELDS" :on-saved="keepSample"/>
    </div>
    <p>{{ t('helpCenter.financeSetup.addressFieldsText') }}</p>
    <p>{{ t('helpCenter.financeSetup.budgetPlanText') }}</p>
  </HelpSection>
</template>
