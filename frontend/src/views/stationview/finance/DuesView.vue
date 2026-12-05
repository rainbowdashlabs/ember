/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import RecordTable from '@/components/table/RecordTable.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {FinanceCategory, FinanceDuesEntry, FinanceDuesPlan, ReadableAccount, ReadableFund} from '@/api/generated/schema'
import {getFinanceSettings, listCategories, listDuesPlans, listMissingDues} from '@/api/finance'
import {listGroups} from '@/api/memberGroups'
import {listChoosableTags} from '@/api/userTags'
import {listCompletions} from '@/api/stationMembers'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {accountNameIn, bookableAccounts, booksOn, loadReach, type FinanceReachView} from '@/components/finance/reach'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useDataTable} from '@/composables/useDataTable'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import {duesEntryColumns, duesPlanColumns} from './duesview/duesColumns'
import DuesEntryTable from './duesview/DuesEntryTable.vue'
import DuesPlanDialog from './duesview/DuesPlanDialog.vue'
import DuesPaymentsDialog from './duesview/DuesPaymentsDialog.vue'
import PayDuesDialog from './duesview/PayDuesDialog.vue'
import {useDuesDialogs} from './duesview/useDuesDialogs'

/**
 * Membership dues for the people who read the accounts they are paid into: the plans with how far each is
 * paid, and the open dues of every plan, who is still missing. Whoever keeps the books of an account sets up
 * a plan for it and books payments right from the open dues. Anybody who reads no account is shown that the
 * page is not theirs.
 */
const {t} = useI18n()
const router = useRouter()
const {stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const plans = ref<FinanceDuesPlan[]>([])
const missing = ref<FinanceDuesEntry[]>([])
const accounts = ref<ReadableAccount[]>([])
const categories = ref<FinanceCategory[]>([])
const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})
const startMonth = ref(1)
const planOpen = ref(false)
const {target, payOpen, paymentsOpen, openFor} = useDuesDialogs()

const myFunds = ref<ReadableFund[]>([])
const reach = computed<FinanceReachView>(() => ({accounts: accounts.value, funds: myFunds.value}))
const bookkeeping = computed(() => bookableAccounts(reach.value))
function keepsBooksOf(accountId: number, fundId: number | null): boolean {
  return booksOn(reach.value, accountId, fundId)
}

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loadedReach, loadedPlans, loadedMissing, settings] = await Promise.all([
    loadReach(), listDuesPlans(), listMissingDues(), getFinanceSettings().catch(() => null),
  ])
  accounts.value = [...loadedReach.accounts]
  myFunds.value = [...loadedReach.funds]
  plans.value = loadedPlans
  missing.value = loadedMissing
  startMonth.value = settings?.yearStartMonth ?? 1
  if (bookkeeping.value.length > 0 && categories.value.length === 0) {
    const [loadedCategories, groups, tags, members] = await Promise.all([
      listCategories().catch(() => []), listGroups().catch(() => []), listChoosableTags().catch(() => []), listCompletions().catch(() => []),
    ])
    categories.value = loadedCategories
    choices.value = {groups, tags, members}
  }
})

function accountName(id: number): string {
  return accountNameIn({accounts: accounts.value, funds: myFunds.value}, id) ?? t('finance.budgets.someAccount')
}

const planTable = useDataTable<FinanceDuesPlan>({
  id: 'finance-dues-plans',
  rows: plans,
  columns: computed(() => duesPlanColumns(t, accountName)),
  rowKey: plan => plan.id,
  sort: {key: 'year', direction: 'desc'},
})

const missingTable = useDataTable<FinanceDuesEntry>({
  id: 'finance-dues-missing',
  rows: missing,
  columns: computed(() => duesEntryColumns(t, true)),
  rowKey: entry => entry.id,
  sort: {key: 'dueOn', direction: 'asc'},
})

async function created(plan: FinanceDuesPlan) {
  await router.push(`/station/finance/dues/${plan.id}`)
}
</script>

<template>
  <ViewContent :title="t('pages.finance-dues.title')" :subtitle="t('pages.finance-dues.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <EmptyState v-if="accounts.length === 0" :message="t('finance.dues.notYours')" data-testid="finance-dues-closed"/>
      <div v-else class="space-y-4">
        <NeutralContainer class="space-y-3">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <SubHeader>{{ t('finance.dues.plansTitle') }}</SubHeader>
            <PrimaryButton v-if="bookkeeping.length > 0" :icon="['fas', 'plus']" data-testid="finance-dues-plan-create" @click="planOpen = true">
              {{ t('finance.dues.createPlan') }}
            </PrimaryButton>
          </div>
          <RecordTable :table="planTable" plain test-id="finance-dues-plans" row-test-id="finance-dues-plan-row">
            <template #cell-name="{row}">
              <AppLink :href="`/station/finance/dues/${row.id}`" class="font-medium">{{ row.name }}</AppLink>
            </template>
            <template #empty>
              <EmptyState :message="t('finance.dues.plansEmpty')"/>
            </template>
          </RecordTable>
        </NeutralContainer>
        <NeutralContainer class="space-y-3">
          <SubHeader>{{ t('finance.dues.missingTitle') }}</SubHeader>
          <DuesEntryTable :table="missingTable" :today="today" :books-of="keepsBooksOf" link-plans :empty-message="t('finance.dues.missingEmpty')"
                          @pay="entry => openFor(entry, 'pay')" @payments="entry => openFor(entry, 'payments')"/>
        </NeutralContainer>
      </div>
    </AsyncSection>
    <DuesPlanDialog v-model="planOpen" :plan="null" :accounts="bookkeeping" :categories="categories" :choices="choices" :today="today" :on-saved="created"/>
    <PayDuesDialog v-model="payOpen" :entry="target" :today="today" :on-paid="reload"/>
    <DuesPaymentsDialog v-model="paymentsOpen" :entry="target" :keeps-books="target !== null && keepsBooksOf(target.accountId, target.fundId)" :start-month="startMonth"
                        :on-changed="reload"/>
  </ViewContent>
</template>
