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
import OverviewGroup from './overviewview/OverviewGroup.vue'
import OverviewAccounts from './overviewview/OverviewAccounts.vue'
import OverviewInvoices from './overviewview/OverviewInvoices.vue'
import OverviewReimbursements from './overviewview/OverviewReimbursements.vue'
import OverviewDues from './overviewview/OverviewDues.vue'
import OverviewBudgets from './overviewview/OverviewBudgets.vue'
import OverviewCategories from './overviewview/OverviewCategories.vue'
import OwnDuesCard from './overviewview/OwnDuesCard.vue'
import OwnInvoicesCard from './overviewview/OwnInvoicesCard.vue'
import OwnReimbursementsCard from './overviewview/OwnReimbursementsCard.vue'
import OwnDonationsCard from './overviewview/OwnDonationsCard.vue'
import {rollUpCategories} from './overviewview/categorySums'
import FinanceSetupChecklist from '@/components/finance/FinanceSetupChecklist.vue'

/**
 * The finance home, the overview. It opens with what concerns the reader: their open and paid dues with the payment
 * code, the reimbursements they asked for, the bank details they are paid back to, and what they donated with the
 * receipts for it. Below follow the sections of the organisation their role reaches: the accounts they read with
 * their balance and the year's sums, the invoices still waiting, the reimbursements waiting for them to sort and
 * those waiting for them to approve or pay, the dues still missing under the plans of accounts they read, the running
 * budgets they see and the year's sums per category, each shown only where there is something in it. A member
 * without a role sees only their own part, never empty boxes. Finance managers see the setup checklist on top
 * until every step is done.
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
const shows = computed(() => {
  const loaded = overview.value
  return {
    accounts: !!loaded && (loaded.accounts.length > 0 || shared.value.length > 0),
    invoices: !!loaded && loaded.openInvoices.count > 0,
    toSort: !!loaded && loaded.sortReimbursements.count > 0,
    toHandle: !!loaded && loaded.handleReimbursements.count > 0,
    dues: !!loaded && loaded.missingDues.count > 0,
    budgets: !!loaded && loaded.budgets.length > 0,
    categories: categorySums.value.length > 0,
  }
})
const reachesOrganisation = computed(() => Object.values(shows.value).some(Boolean))
</script>

<template>
  <ViewContent :title="t('pages.finance-overview.title')" :subtitle="t('pages.finance-overview.subtitle')">
    <div class="space-y-6">
      <FinanceSetupChecklist until-done/>
      <OverviewGroup :title="t('finance.overview.forMe')" data-testid="finance-overview-for-me">
        <OwnDuesCard/>
        <OwnInvoicesCard/>
        <OwnReimbursementsCard :timezone="stationTimezone"/>
        <OwnBankCard :name="name" :timezone="stationTimezone"/>
        <OwnDonationsCard/>
      </OverviewGroup>
      <FailureAlert :failure="failure"/>
      <Spinner v-if="loading" size="lg"/>
      <OverviewGroup v-else-if="overview && reachesOrganisation" :title="t('finance.overview.organisation')"
                     data-testid="finance-overview-organisation">
        <OverviewAccounts v-if="shows.accounts" :accounts="overview.accounts" :shared="shared" :year-label="yearLabel"/>
        <OverviewInvoices v-if="shows.invoices" :invoices="overview.openInvoices"/>
        <OverviewReimbursements v-if="shows.toSort" :reimbursements="overview.sortReimbursements"
                                :title="t('finance.overview.reimbursementsToSort')" test-id="finance-overview-reimbursements-to-sort"/>
        <OverviewReimbursements v-if="shows.toHandle" :reimbursements="overview.handleReimbursements"
                                :title="t('finance.overview.reimbursementsToHandle')" test-id="finance-overview-reimbursements"/>
        <OverviewDues v-if="shows.dues" :dues="overview.missingDues" :today="today"/>
        <OverviewBudgets v-if="shows.budgets" :budgets="overview.budgets"/>
        <OverviewCategories v-if="shows.categories" :sums="categorySums" :year-label="yearLabel"/>
      </OverviewGroup>
    </div>
  </ViewContent>
</template>
