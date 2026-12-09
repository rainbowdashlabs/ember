/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import {
  StationModule,
  StationPermission,
  type FinanceCategory,
  type FinanceReimbursement,
  type ReadableAccount,
  type ReadableFund,
} from '@/api/generated/schema'
import {listCategories, listMyFunds, listReadableAccounts, listReimbursements} from '@/api/finance'
import {accountNameIn, wholeBookkeeping, type FinanceReachView} from '@/components/finance/reach'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useDataTable} from '@/composables/useDataTable'
import {usePermissions} from '@/composables/usePermissions'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import {reimbursementColumns} from './reimbursementsview/reimbursementColumns'
import ApproveReimbursementDialog from './reimbursementsview/ApproveReimbursementDialog.vue'
import PayReimbursementDialog from './reimbursementsview/PayReimbursementDialog.vue'
import RejectReimbursementDialog from './reimbursementsview/RejectReimbursementDialog.vue'
import ReimbursementTable from './reimbursementsview/ReimbursementTable.vue'

/**
 * The reimbursements members asked for, for the people who keep the books: the submitted ones to approve or
 * reject, the approved ones to pay, and the paid ones. Each is listed where its receipt is read, on its account
 * or in the inbox for whoever sorts it. Only the keepers of whole accounts handle them, so a keeper of one fund
 * alone is shown that the page is not theirs, as is anybody who keeps no books. One's own reimbursement is listed
 * without actions, since a second person approves, pays or rejects it. An account is named wherever the reader
 * reaches it, as a whole or through one of its funds.
 */
const {t} = useI18n()
const {stationTimezone, sessionInfo} = useSession()
const ownMemberId = computed(() => sessionInfo.value?.member?.id ?? null)
const {hasPermission, isModuleEnabled} = usePermissions()
const today = computed(() => stationToday(stationTimezone.value))
const reimbursements = ref<FinanceReimbursement[]>([])
const accounts = ref<ReadableAccount[]>([])
const myFunds = ref<ReadableFund[]>([])
const categories = ref<FinanceCategory[]>([])
const target = ref<FinanceReimbursement | null>(null)
const approveOpen = ref(false)
const payOpen = ref(false)
const rejectOpen = ref(false)

const reach = computed<FinanceReachView>(() => ({accounts: accounts.value, funds: myFunds.value}))
const bookkeeping = computed(() => wholeBookkeeping(reach.value))
const handles = computed(() => bookkeeping.value.length > 0
  || (isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER)))

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loaded, readable, loadedFunds, loadedCategories] = await Promise.all([
    listReimbursements(), listReadableAccounts().catch(() => []), listMyFunds().catch(() => []), listCategories().catch(() => []),
  ])
  reimbursements.value = loaded
  accounts.value = readable
  myFunds.value = loadedFunds
  categories.value = loadedCategories
})

function accountName(id: number): string {
  return accountNameIn(reach.value, id) ?? t('finance.budgets.someAccount')
}

function open(reimbursement: FinanceReimbursement, dialog: 'approve' | 'pay' | 'reject') {
  target.value = reimbursement
  approveOpen.value = dialog === 'approve'
  payOpen.value = dialog === 'pay'
  rejectOpen.value = dialog === 'reject'
}

const table = useDataTable<FinanceReimbursement>({
  id: 'finance-reimbursements',
  rows: reimbursements,
  columns: computed(() => reimbursementColumns(t, accountName, stationTimezone.value)),
  rowKey: entry => entry.id,
  sort: {key: 'createdAt', direction: 'desc'},
})
</script>

<template>
  <ViewContent :title="t('pages.finance-reimbursements.title')" :subtitle="t('pages.finance-reimbursements.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <EmptyState v-if="!handles" :message="t('finance.reimbursements.notYours')" data-testid="finance-reimbursements-closed"/>
      <div v-else class="space-y-4">
        <div class="flex justify-end">
          <TableColumnPicker :table="table"/>
        </div>
        <ReimbursementTable :table="table" :own-member-id="ownMemberId" @approve="entry => open(entry, 'approve')" @pay="entry => open(entry, 'pay')"
                            @reject="entry => open(entry, 'reject')"/>
      </div>
    </AsyncSection>
    <ApproveReimbursementDialog v-model="approveOpen" :reimbursement="target" :accounts="bookkeeping" :categories="categories" :on-approved="reload"/>
    <PayReimbursementDialog v-model="payOpen" :reimbursement="target" :today="today" :on-paid="reload"/>
    <RejectReimbursementDialog v-model="rejectOpen" :reimbursement="target" :on-rejected="reload"/>
  </ViewContent>
</template>
