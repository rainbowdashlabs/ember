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
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {
  AccountAccess,
  ReimbursementStatus,
  StationModule,
  StationPermission,
  type FinanceCategory,
  type FinanceReimbursement,
  type ReadableAccount,
  type ReadableFund,
  type ReimbursementTargets,
} from '@/api/generated/schema'
import {listCategories, listMyFunds, listReadableAccounts, listReimbursements, listReimbursementTargets, returnReimbursement} from '@/api/finance'
import {accountNameIn, booksOn, type FinanceReachView} from '@/components/finance/reach'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useDataTable} from '@/composables/useDataTable'
import {usePermissions} from '@/composables/usePermissions'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import {reimbursementColumns} from './reimbursementsview/reimbursementColumns'
import ApproveReimbursementDialog from './reimbursementsview/ApproveReimbursementDialog.vue'
import AssignReimbursementDialog from './reimbursementsview/AssignReimbursementDialog.vue'
import PayReimbursementDialog from './reimbursementsview/PayReimbursementDialog.vue'
import RejectReimbursementDialog from './reimbursementsview/RejectReimbursementDialog.vue'
import ReimbursementTable from './reimbursementsview/ReimbursementTable.vue'

/**
 * The reimbursements members filed with the organisation, in two parts. To sort: the ones waiting for an account and
 * fund, for whoever sorts reimbursements (the finance managers and the keepers of whole accounts), who assign them
 * or reject them. To approve and pay: the ones assigned to an account or fund the reader keeps the books of, or that
 * nobody else keeps, which they approve, pay, take back to sorting or reject. What the reader may do with each comes
 * from the server; somebody who neither sorts nor keeps any books is shown that the page is not theirs. One's own
 * reimbursement is listed without actions, since a second person acts on it.
 */
const {t} = useI18n()
const {stationTimezone, sessionInfo} = useSession()
const ownMemberId = computed(() => sessionInfo.value?.member?.id ?? null)
const {hasPermission, isModuleEnabled} = usePermissions()
const today = computed(() => stationToday(stationTimezone.value))
const reimbursements = ref<FinanceReimbursement[]>([])
const accounts = ref<ReadableAccount[]>([])
const myFunds = ref<ReadableFund[]>([])
const NO_TARGETS: ReimbursementTargets = {accounts: [], partners: []}
const targets = ref<ReimbursementTargets>(NO_TARGETS)
const categories = ref<FinanceCategory[]>([])
const target = ref<FinanceReimbursement | null>(null)
const assignOpen = ref(false)
const approveOpen = ref(false)
const payOpen = ref(false)
const rejectOpen = ref(false)

const reach = computed<FinanceReachView>(() => ({accounts: accounts.value, funds: myFunds.value}))
const keepsBooks = computed(() => accounts.value.some(readable => booksOn(reach.value, readable.account.id, null))
  || myFunds.value.some(entry => booksOn(reach.value, entry.account.id, entry.fund.id)))
const works = computed(() => keepsBooks.value
  || (isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER)))

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loaded, readable, loadedFunds, loadedCategories] = await Promise.all([
    listReimbursements(), listReadableAccounts().catch(() => []), listMyFunds().catch(() => []), listCategories().catch(() => []),
  ])
  reimbursements.value = loaded
  accounts.value = readable
  myFunds.value = loadedFunds
  categories.value = loadedCategories
  const sorts = loaded.some(entry => entry.sorts) || hasPermission(StationPermission.FINANCE_MANAGER)
    || readable.some(entry => entry.access === AccountAccess.BOOKKEEPER)
  targets.value = sorts ? await listReimbursementTargets().catch(() => NO_TARGETS) : NO_TARGETS
})

/** Whether a reimbursement belongs with the ones to approve and pay rather than the ones to sort. */
function inHandling(reimbursement: FinanceReimbursement): boolean {
  return reimbursement.status !== ReimbursementStatus.SUBMITTED && (reimbursement.handles || !reimbursement.sorts)
}

const toSort = computed(() => reimbursements.value.filter(entry => !inHandling(entry)))
const toHandle = computed(() => reimbursements.value.filter(inHandling))

/** Where a reimbursement is assigned: an own account with its fund, a partner's account, or nothing yet. */
function placeName(reimbursement: FinanceReimbursement): string {
  if (reimbursement.formerPartner) return t('finance.reimbursements.atFormerPartner')
  if (reimbursement.remoteState !== null) return partnerPlace(reimbursement)
  const accountId = reimbursement.accountId
  if (accountId === null) return ''
  const known = targets.value.accounts.find(entry => entry.accountId === accountId)
  const fund = known?.funds.find(entry => entry.id === reimbursement.fundId)
    ?? myFunds.value.find(entry => entry.fund.id === reimbursement.fundId)?.fund
  const account = known?.accountName ?? accountNameIn(reach.value, accountId) ?? t('finance.budgets.someAccount')
  return fund && fund.name !== account ? `${account} · ${fund.name}` : account
}

function partnerPlace(reimbursement: FinanceReimbursement): string {
  const known = targets.value.partners.find(entry => entry.partnerAccountId === reimbursement.partnerAccountId)
  return known
    ? t('finance.reimbursements.partnerAccount', {account: known.accountName, partner: known.partnerName})
    : t('finance.reimbursements.atPartner')
}

function keeps(reimbursement: FinanceReimbursement): boolean {
  return reimbursement.accountId !== null && booksOn(reach.value, reimbursement.accountId, reimbursement.fundId)
}

function open(reimbursement: FinanceReimbursement, dialog: 'assign' | 'approve' | 'pay' | 'reject') {
  target.value = reimbursement
  assignOpen.value = dialog === 'assign'
  approveOpen.value = dialog === 'approve'
  payOpen.value = dialog === 'pay'
  rejectOpen.value = dialog === 'reject'
}

const returning = useAsyncAction(async (reimbursement: FinanceReimbursement) => {
  await returnReimbursement(reimbursement.id)
  await reload()
})

const columns = computed(() => reimbursementColumns(t, placeName, stationTimezone.value))
const sortTable = useDataTable<FinanceReimbursement>({
  id: 'finance-reimbursements-sort',
  rows: toSort,
  columns,
  rowKey: entry => entry.id,
  sort: {key: 'createdAt', direction: 'asc'},
})
const handleTable = useDataTable<FinanceReimbursement>({
  id: 'finance-reimbursements',
  rows: toHandle,
  columns,
  rowKey: entry => entry.id,
  sort: {key: 'createdAt', direction: 'desc'},
})
</script>

<template>
  <ViewContent :title="t('pages.finance-reimbursements.title')" :subtitle="t('pages.finance-reimbursements.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <EmptyState v-if="!works" :message="t('finance.reimbursements.notYours')" data-testid="finance-reimbursements-closed"/>
      <div v-else class="space-y-6">
        <FailureAlert :failure="returning.failure.value"/>
        <section v-if="toSort.length > 0" class="space-y-2" data-testid="finance-reimbursements-to-sort">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <SubHeader>{{ t('finance.reimbursements.toSort') }}</SubHeader>
            <TableColumnPicker :table="sortTable"/>
          </div>
          <ReimbursementTable :table="sortTable" test-id="finance-reimbursements-sort" :empty-message="t('finance.reimbursements.empty')"
                              :own-member-id="ownMemberId" :keeps="keeps" @assign="entry => open(entry, 'assign')"
                              @reject="entry => open(entry, 'reject')" @return="returning.run"/>
        </section>
        <section class="space-y-2" data-testid="finance-reimbursements-to-handle">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <SubHeader>{{ t('finance.reimbursements.toHandle') }}</SubHeader>
            <TableColumnPicker :table="handleTable"/>
          </div>
          <ReimbursementTable :table="handleTable" test-id="finance-reimbursements" :empty-message="t('finance.reimbursements.empty')"
                              :own-member-id="ownMemberId" :keeps="keeps" @assign="entry => open(entry, 'assign')"
                              @approve="entry => open(entry, 'approve')" @pay="entry => open(entry, 'pay')"
                              @reject="entry => open(entry, 'reject')" @return="returning.run"/>
        </section>
      </div>
    </AsyncSection>
    <AssignReimbursementDialog v-model="assignOpen" :reimbursement="target" :targets="targets" :on-assigned="reload"/>
    <ApproveReimbursementDialog v-model="approveOpen" :reimbursement="target" :account-name="target ? placeName(target) : ''" :categories="categories"
                                :on-approved="reload"/>
    <PayReimbursementDialog v-model="payOpen" :reimbursement="target" :today="today" :on-paid="reload"/>
    <RejectReimbursementDialog v-model="rejectOpen" :reimbursement="target" :on-rejected="reload"/>
  </ViewContent>
</template>
