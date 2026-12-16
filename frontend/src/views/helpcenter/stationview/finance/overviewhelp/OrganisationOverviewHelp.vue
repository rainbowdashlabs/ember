/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import OverviewAccounts from '@/views/stationview/finance/overviewview/OverviewAccounts.vue'
import OverviewInvoices from '@/views/stationview/finance/overviewview/OverviewInvoices.vue'
import OverviewReimbursements from '@/views/stationview/finance/overviewview/OverviewReimbursements.vue'
import OverviewDues from '@/views/stationview/finance/overviewview/OverviewDues.vue'
import OverviewBudgets from '@/views/stationview/finance/overviewview/OverviewBudgets.vue'
import OverviewCategories from '@/views/stationview/finance/overviewview/OverviewCategories.vue'
import {rollUpCategories} from '@/views/stationview/finance/overviewview/categorySums'
import {SAMPLE_CATEGORIES, SAMPLE_OVERVIEW, SAMPLE_TODAY} from '../sampleFinance'

/**
 * The part of the overview below "Für mich": the sections of the organisation the reader's role reaches, each shown
 * only where something is in it. The samples sit in an inert block.
 */
const {t} = useI18n()
const sums = rollUpCategories(SAMPLE_OVERVIEW.categories, SAMPLE_CATEGORIES)
</script>

<template>
  <HelpSection :title="t('helpCenter.financeOverview.organisationTitle')">
    <p>{{ t('helpCenter.financeOverview.overviewText') }}</p>
    <div inert class="space-y-4">
      <OverviewAccounts :accounts="SAMPLE_OVERVIEW.accounts" year-label="2026"/>
      <OverviewInvoices :invoices="SAMPLE_OVERVIEW.openInvoices"/>
      <OverviewReimbursements :reimbursements="SAMPLE_OVERVIEW.sortReimbursements" :title="t('finance.overview.reimbursementsToSort')"
                              test-id="help-finance-overview-reimbursements-to-sort"/>
      <OverviewReimbursements :reimbursements="SAMPLE_OVERVIEW.handleReimbursements" :title="t('finance.overview.reimbursementsToHandle')"
                              test-id="help-finance-overview-reimbursements"/>
      <OverviewDues :dues="SAMPLE_OVERVIEW.missingDues" :today="SAMPLE_TODAY"/>
      <OverviewBudgets :budgets="SAMPLE_OVERVIEW.budgets"/>
      <OverviewCategories :sums="sums" year-label="2026"/>
    </div>
    <p>{{ t('helpCenter.financeOverview.overviewEmptyText') }}</p>
  </HelpSection>
</template>
