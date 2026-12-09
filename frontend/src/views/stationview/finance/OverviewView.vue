/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {getFinanceOverview, listCategories} from '@/api/finance'
import {getFederatedOverview} from '@/api/financeFederation'
import type {FederatedOverviewAccount, FinanceCategory, FinanceOverview} from '@/api/generated/schema'
import {financialYearLabel} from '@/components/finance/financialYear'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import OwnBankCard from './overviewview/OwnBankCard.vue'
import OverviewAccounts from './overviewview/OverviewAccounts.vue'
import OverviewInvoices from './overviewview/OverviewInvoices.vue'
import OverviewReimbursements from './overviewview/OverviewReimbursements.vue'
import OverviewDues from './overviewview/OverviewDues.vue'
import OverviewBudgets from './overviewview/OverviewBudgets.vue'
import OverviewCategories from './overviewview/OverviewCategories.vue'
import OwnDuesCard from './overviewview/OwnDuesCard.vue'
import OwnReimbursementsCard from './overviewview/OwnReimbursementsCard.vue'
import OwnDonationsCard from './overviewview/OwnDonationsCard.vue'
import {rollUpCategories} from './overviewview/categorySums'

/**
 * The station's finances as far as the reader reads them, and the reader's own side of them. The
 * accounts they read with their balance and the year's sums, the invoices still waiting, the reimbursements
 * waiting for them to sort and those waiting for them to approve or pay, the dues still missing under the plans of accounts they read, the running
 * budgets they see and the year's sums per category, each shown only where there is something in it;
 * then one card per matter of the reader's own: their dues, the reimbursements they asked for, what they
 * donated with the receipts for it, and the bank details they are paid back to. A member who reads no account
 * sees only their own part, never empty boxes.
 */
const {t} = useI18n()
const {sessionInfo, stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const name = computed(() => {
  const account = sessionInfo.value?.account
  return account ? `${account.firstName} ${account.lastName}`.trim() : ''
})

const shared = ref<FederatedOverviewAccount[]>([])
const overview = ref<FinanceOverview | null>(null)
const categories = ref<FinanceCategory[]>([])

const {loading, failure} = useAsyncLoader(async () => {
  const [loaded, loadedShared] = await Promise.all([getFinanceOverview(), getFederatedOverview().catch(() => [])])
  shared.value = loadedShared
  categories.value = loaded.categories.some(total => total.parentId !== null) ? await listCategories() : []
  overview.value = loaded
})

const yearLabel = computed(() => overview.value
  ? financialYearLabel(overview.value.year, Number(overview.value.yearStart.slice(5, 7)))
  : '')
const categorySums = computed(() => overview.value ? rollUpCategories(overview.value.categories, categories.value) : [])
</script>

<template>
  <ViewContent :title="t('pages.finance-overview.title')" :subtitle="t('pages.finance-overview.subtitle')">
    <div class="space-y-6">
      <FailureAlert :failure="failure"/>
      <Spinner v-if="loading" size="lg"/>
      <template v-else-if="overview">
        <OverviewAccounts v-if="overview.accounts.length > 0 || shared.length > 0" :accounts="overview.accounts" :shared="shared" :year-label="yearLabel"/>
        <OverviewInvoices v-if="overview.openInvoices.count > 0" :invoices="overview.openInvoices"/>
        <OverviewReimbursements v-if="overview.sortReimbursements.count > 0" :reimbursements="overview.sortReimbursements"
                                :title="t('finance.overview.reimbursementsToSort')" test-id="finance-overview-reimbursements-to-sort"/>
        <OverviewReimbursements v-if="overview.handleReimbursements.count > 0" :reimbursements="overview.handleReimbursements"
                                :title="t('finance.overview.reimbursementsToHandle')" test-id="finance-overview-reimbursements"/>
        <OverviewDues v-if="overview.missingDues.count > 0" :dues="overview.missingDues" :today="today"/>
        <OverviewBudgets v-if="overview.budgets.length > 0" :budgets="overview.budgets"/>
        <OverviewCategories v-if="categorySums.length > 0" :sums="categorySums" :year-label="yearLabel"/>
      </template>
      <OwnDuesCard/>
      <OwnReimbursementsCard :timezone="stationTimezone"/>
      <OwnDonationsCard/>
      <OwnBankCard :name="name" :timezone="stationTimezone"/>
    </div>
  </ViewContent>
</template>
