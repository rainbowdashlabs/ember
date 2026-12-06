/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {fundLabel} from '@/components/finance/accounts'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {
  FinanceDocumentKind,
  type FinanceCategory,
  type FinanceDuesEntry,
  type FinanceDuesPlan,
  type FinanceFund,
  type FinanceReachedPartnerAccount,
  type ReadableAccount,
  type ReadableFund,
} from '@/api/generated/schema'
import {
  deleteDuesPlan,
  getDuesPlan,
  getFinanceDocumentFile,
  getFinanceSettings,
  issueDuesInvoice,
  listCategories,
  listDuesEntries,
  removeDuesEntry,
  unwaiveDues,
} from '@/api/finance'
import {listGroups} from '@/api/memberGroups'
import {bookableAccounts, booksOn, booksTarget, type FinanceReachView, loadReach, targetNameIn} from '@/components/finance/reach'
import {localFinanceSource} from '@/components/finance/financeSource'
import {listChoosableTags} from '@/api/userTags'
import {listCompletions} from '@/api/stationMembers'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {formatCents} from '@/components/finance/money'
import {duesLeft} from '@/components/finance/dues'
import IssueDocumentDialog, {type IssueOptions} from '@/components/finance/IssueDocumentDialog.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {useDataTable} from '@/composables/useDataTable'
import {useSession} from '@/composables/useSession'
import {formatDate, stationToday} from '@/util/format'
import {saveBlob} from '@/util/saveBlob'
import {duesEntryColumns} from './duesview/duesColumns'
import AddDuesMembersDialog from './duesview/AddDuesMembersDialog.vue'
import DuesAmountDialog from './duesview/DuesAmountDialog.vue'
import DuesEntryTable from './duesview/DuesEntryTable.vue'
import DuesPaymentsDialog from './duesview/DuesPaymentsDialog.vue'
import DuesPlanDialog from './duesview/DuesPlanDialog.vue'
import PayDuesDialog from './duesview/PayDuesDialog.vue'
import WaiveDuesDialog from './duesview/WaiveDuesDialog.vue'
import {useDuesDialogs} from './duesview/useDuesDialogs'
import {usePermissions} from '@/composables/usePermissions'
import {StationModule, StationPermission} from '@/api/generated/schema'

/**
 * One dues plan: what it asks of whom, and how far each member has paid. Whoever keeps the books of its
 * account changes the plan, adds members, books payments, lets dues go, changes what one member owes and
 * removes the plan while nothing was paid under it, and issues an invoice for open dues. Everybody else who reads the account reads it as it
 * stands.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const planId = computed(() => Number(route.params.id))
const plan = ref<FinanceDuesPlan | null>(null)
const entries = ref<FinanceDuesEntry[]>([])
const accounts = ref<ReadableAccount[]>([])
const categories = ref<FinanceCategory[]>([])
const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})
const startMonth = ref(1)
const editOpen = ref(false)
const addOpen = ref(false)
const {target, payOpen, paymentsOpen, amountOpen, waiveOpen, openFor} = useDuesDialogs()

const myFunds = ref<ReadableFund[]>([])
const partners = ref<FinanceReachedPartnerAccount[]>([])
const {hasPermission, isModuleEnabled} = usePermissions()
const managesFinances = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))
const reach = computed<FinanceReachView>(() => ({accounts: accounts.value, funds: myFunds.value, partners: partners.value, managesFinances: managesFinances.value}))
const bookkeeping = computed(() => bookableAccounts(reach.value))
const keepsBooks = computed(() => plan.value !== null && booksTarget(reach.value, plan.value))
const funds = ref<FinanceFund[]>([])
const fundsOfWhole = ref(true)
const accountName = computed(() => {
  const current = plan.value
  const gone = current !== null && current.accountId === null && current.partnerAccountId === null
  const name = current ? targetNameIn(reach.value, current) ?? (gone ? t('finance.dues.targetGone') : '') : ''
  const fund = funds.value.find(entry => entry.id === plan.value?.fundId)
  const namesFund = fund !== undefined && (funds.value.length > 1 || !fundsOfWhole.value)
  return namesFund ? fundLabel(name, fund.name) : name
})

function keepsWholeOf(accountId: number | null): boolean {
  return accountId !== null && booksOn({accounts: accounts.value, funds: []}, accountId, null)
}

function booksOf(): boolean {
  return keepsBooks.value
}

async function reloadPlan() {
  const [loadedPlan, loadedEntries] = await Promise.all([getDuesPlan(planId.value), listDuesEntries(planId.value)])
  plan.value = loadedPlan
  entries.value = loadedEntries
}

const {loading, failure} = useAsyncLoader(async () => {
  const [loadedReach, settings] = await Promise.all([loadReach(), getFinanceSettings().catch(() => null), reloadPlan()])
  accounts.value = [...loadedReach.accounts]
  myFunds.value = [...loadedReach.funds]
  startMonth.value = settings?.yearStartMonth ?? 1
  partners.value = [...(loadedReach.partners ?? [])]
  const accountId = plan.value?.accountId
  fundsOfWhole.value = true
  funds.value = accountId === undefined || accountId === null
    ? []
    : await localFinanceSource().funds(accountId).catch(() => {
      fundsOfWhole.value = false
      return myFunds.value.filter(entry => entry.account.id === accountId).map(entry => entry.fund)
    })
  if (keepsBooks.value) {
    const [loadedCategories, groups, tags, members] = await Promise.all([
      listCategories().catch(() => []), listGroups().catch(() => []), listChoosableTags().catch(() => []), listCompletions().catch(() => []),
    ])
    categories.value = loadedCategories
    choices.value = {groups, tags, members}
  }
})

const table = useDataTable<FinanceDuesEntry>({
  id: 'finance-dues-entries',
  rows: entries,
  columns: computed(() => duesEntryColumns(t, false)),
  rowKey: entry => entry.id,
  sort: {key: 'member', direction: 'asc'},
})

const unwaiving = useAsyncAction(async (entry: FinanceDuesEntry) => {
  await unwaiveDues(entry.id)
  await reloadPlan()
})

const {show: removeEntryOpen, target: removing, requestDelete: requestRemoveEntry, confirm: confirmRemoveEntry, failure: removeEntryFailure} =
  useConfirmDelete<FinanceDuesEntry>({
    onDelete: entry => removeDuesEntry(entry.id),
    onSuccess: () => reloadPlan(),
  })

const invoiceOpen = ref(false)
const invoiceFor = ref<FinanceDuesEntry | null>(null)
const invoiceSummary = computed(() => invoiceFor.value
  ? t('finance.dues.summary', {member: invoiceFor.value.memberName, plan: invoiceFor.value.planName, amount: formatCents(duesLeft(invoiceFor.value))})
  : '')

function askInvoice(entry: FinanceDuesEntry) {
  invoiceFor.value = entry
  invoiceOpen.value = true
}

async function issueInvoice(options: IssueOptions) {
  if (!invoiceFor.value) return
  await issueDuesInvoice(invoiceFor.value.id, options)
}

const saveInvoice = useAsyncAction(async (entry: FinanceDuesEntry) => {
  if (entry.documentId === null) return
  await saveBlob(await getFinanceDocumentFile(entry.documentId), `${entry.planName} ${entry.memberName}.pdf`)
})

const {show: deleteOpen, requestDelete, confirm: confirmDelete, failure: deleteFailure} = useConfirmDelete<FinanceDuesPlan>({
  onDelete: doomed => deleteDuesPlan(doomed.id),
  onSuccess: async () => { await router.push({name: 'finance-dues'}) },
})
</script>

<template>
  <ViewContent :title="plan?.name ?? t('pages.finance-dues-plan.title')" :subtitle="t('pages.finance-dues-plan.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="plan" class="space-y-4">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <MutedText tag="p" data-testid="finance-dues-plan-facts">
            {{ accountName }} · {{ plan.year }} · {{ t('finance.dues.dueOn', {date: formatDate(plan.dueOn)}) }} · {{ formatCents(plan.amountCents) }}
          </MutedText>
          <ButtonRow>
            <SecondaryButton v-if="plan.sourceEventId !== null && plan.sourceEventDate !== null" :icon="['fas', 'calendar']"
                             :to="{name: 'event-detail-date', params: {id: plan.sourceEventId, date: plan.sourceEventDate}}"
                             data-testid="finance-dues-plan-event">
              {{ t('finance.dues.event.toEvent', {date: formatDate(plan.sourceEventDate)}) }}
            </SecondaryButton>
            <SecondaryButton :icon="['fas', 'chevron-left']" :to="{name: 'finance-dues'}">{{ t('finance.dues.back') }}</SecondaryButton>
          </ButtonRow>
        </div>
        <div v-if="keepsBooks" class="flex items-center gap-2">
          <SecondaryButton :icon="['fas', 'user-plus']" data-testid="finance-dues-plan-add" @click="addOpen = true">{{ t('finance.dues.addMembers') }}</SecondaryButton>
          <ActionsMenu :label="t('finance.dues.planMenu')" test-id="finance-dues-plan-menu">
            <DropdownMenuItem :icon="['fas', 'pen']" data-testid="finance-dues-plan-edit" @click="editOpen = true">{{ t('finance.dues.editPlan') }}</DropdownMenuItem>
            <DropdownMenuItem :icon="['fas', 'trash']" destructive data-testid="finance-dues-plan-delete" @click="requestDelete(plan)">
              {{ t('finance.dues.deletePlan') }}
            </DropdownMenuItem>
          </ActionsMenu>
        </div>
        <FailureAlert :failure="deleteFailure ?? removeEntryFailure ?? unwaiving.failure.value ?? saveInvoice.failure.value"/>
        <NeutralContainer class="space-y-3">
          <div class="flex justify-end">
            <TableColumnPicker :table="table"/>
          </div>
          <DuesEntryTable :table="table" :today="today" :books-of="booksOf" :keeps-whole="keepsWholeOf" :empty-message="t('finance.dues.entriesEmpty')"
                          @pay="entry => openFor(entry, 'pay')" @payments="entry => openFor(entry, 'payments')"
                          @amount="entry => openFor(entry, 'amount')" @waive="entry => openFor(entry, 'waive')"
                          @unwaive="unwaiving.run" @remove="requestRemoveEntry" @invoice="askInvoice" @invoice-file="saveInvoice.run"/>
        </NeutralContainer>
      </div>
    </AsyncSection>
    <template v-if="plan">
      <DuesPlanDialog v-model="editOpen" :plan="plan" :accounts="bookkeeping" :partners="partners" :categories="categories" :choices="choices" :today="today"
                      :on-saved="reloadPlan"/>
      <AddDuesMembersDialog v-model="addOpen" :plan="plan" :choices="choices" :on-added="reloadPlan"/>
    </template>
    <PayDuesDialog v-model="payOpen" :entry="target" :today="today" :on-paid="reloadPlan"/>
    <DuesPaymentsDialog v-model="paymentsOpen" :entry="target" :keeps-books="keepsBooks" :start-month="startMonth" :on-changed="reloadPlan"/>
    <DuesAmountDialog v-model="amountOpen" :entry="target" :on-changed="reloadPlan"/>
    <IssueDocumentDialog v-model="invoiceOpen" :kind="FinanceDocumentKind.INVOICE" :title="t('finance.dues.issueInvoice')"
                         :summary="invoiceSummary" :today="today" asks-due-date :issue="issueInvoice" :on-issued="reloadPlan"/>
    <WaiveDuesDialog v-model="waiveOpen" :entry="target" :on-waived="reloadPlan"/>
    <ConfirmDeleteModal v-model="removeEntryOpen" :message="t('finance.dues.removeEntryConfirm', {member: removing?.memberName ?? ''})"
                        confirm-test-id="finance-dues-remove-confirm" @confirm="confirmRemoveEntry"/>
    <ConfirmDeleteModal v-model="deleteOpen" :message="t('finance.dues.deleteConfirm')" confirm-test-id="finance-dues-plan-delete-confirm"
                        @confirm="confirmDelete"/>
  </ViewContent>
</template>
