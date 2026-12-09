/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ChangeHistory from '@/components/finance/ChangeHistory.vue'
import InvoiceStatusBadge from '@/components/finance/InvoiceStatusBadge.vue'
import {
  AccountAccess,
  ChangeSubject,
  InvoiceDirection,
  InvoiceStatus,
  StationModule,
  StationPermission,
  type Counterparty,
  type FinanceCategory,
  type FinanceFund,
  type InvoiceView,
  type MemberCompletion,
  type ReadableAccount,
  type ReadableFund,
} from '@/api/generated/schema'
import {localFinanceSource, partnerFinanceSource} from '@/components/finance/financeSource'
import {invoiceDraft, invoiceProblem, invoiceRequest, mayHandle, readyForApproval, type InvoiceFormDraft} from '@/components/finance/invoices'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {usePermissions} from '@/composables/usePermissions'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import InvoiceActions from './invoicedetailview/InvoiceActions.vue'
import InvoiceFacts from './invoicedetailview/InvoiceFacts.vue'
import InvoiceForm from './invoicedetailview/InvoiceForm.vue'
import InvoicePreview from './invoicedetailview/InvoicePreview.vue'
import InvoicePayment from './invoicedetailview/InvoicePayment.vue'
import PayClaimDialog from '@/components/finance/PayClaimDialog.vue'
import InvoiceBudgetLine from './invoicedetailview/InvoiceBudgetLine.vue'
import {listMyFunds} from '@/api/finance'
import {accountNameIn, bookableAccounts, booksOn, wholeBookkeeping, type FinanceReachView} from '@/components/finance/reach'
import {financialYearOf} from '@/components/finance/financialYear'
import InvoiceReadingPanel from './invoicedetailview/InvoiceReadingPanel.vue'
import InvoiceProcurements from './invoicedetailview/InvoiceProcurements.vue'
import InvoicePositionsPanel from './invoicedetailview/InvoicePositionsPanel.vue'
import CounterpartyDialog from './addressbookview/CounterpartyDialog.vue'
import {offersAddressBookEntry, readingEntry} from '@/components/finance/invoiceReading'

/**
 * One invoice: its file beside what is known about it. Whoever handles it fills in the form, lets it
 * out of the inbox once it names an account, an amount and a category, cancels or reopens it, and
 * deletes it; whoever keeps the books of its account pays it once it is open, and takes a payment back.
 * Everybody else reads it as it stands, and a paid invoice is read as it stands by everybody, with how
 * it was paid above it. The receipt of the reader's own reimbursement is read as it stands too, with a hint
 * that a second person changes, approves, pays it and takes its payment back.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {hasPermission, isModuleEnabled} = usePermissions()
const {stationTimezone} = useSession()
const invoiceId = computed(() => Number(route.params.id))
const source = computed(() => route.params.stationUid
  ? partnerFinanceSource(String(route.params.stationUid), String(route.params.accountUid))
  : localFinanceSource())

const view = ref<InvoiceView | null>(null)
const draft = ref<InvoiceFormDraft | null>(null)
const accounts = ref<ReadableAccount[]>([])
const categories = ref<FinanceCategory[]>([])
const members = ref<MemberCompletion[]>([])
const counterparties = ref<Counterparty[]>([])

const managesFinances = computed(() => source.value.partner === null
  && isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))
const myFunds = ref<ReadableFund[]>([])
const reach = computed<FinanceReachView>(() => ({accounts: accounts.value, funds: myFunds.value}))
const bookkeeperOf = computed(() => wholeBookkeeping(reach.value).map(account => account.id))
function keepsFund(fundId: number | null | undefined): boolean {
  return fundId != null && myFunds.value.some(entry => entry.fund.id === fundId && entry.access === AccountAccess.BOOKKEEPER)
}
function keepsBooksOf(accountId: number | null | undefined, fundId: number | null | undefined): boolean {
  return accountId != null && booksOn(reach.value, accountId, fundId)
}
const handles = computed(() => view.value !== null && !view.value.ownReceipt
  && mayHandle(view.value.invoice, bookkeeperOf.value, managesFinances.value, keepsFund))
const accountChoices = computed(() => {
  const invoiceAccount = view.value?.invoice.accountId
  const current = accounts.value.find(readable => readable.account.id === invoiceAccount)?.account
    ?? myFunds.value.find(entry => entry.account.id === invoiceAccount)?.account
  const bookable = bookableAccounts(reach.value).filter(account => !account.archived)
  return [...(current ? [current] : []), ...bookable.filter(account => account.id !== current?.id)]
})
const approvable = computed(() => draft.value !== null && readyForApproval(draft.value) && keepsBooksOf(draft.value.accountId, draft.value.fundId))
const savable = computed(() => draft.value !== null && invoiceProblem(draft.value) === null)
const keepsAccountBooks = computed(() => view.value?.invoice.accountId != null && !view.value.ownReceipt
  && keepsBooksOf(view.value.invoice.accountId, view.value.invoice.fundId))
const payable = computed(() => view.value?.invoice.status === InvoiceStatus.OPEN && !view.value.invoice.billsDues && keepsAccountBooks.value)
const accountName = computed(() => accountNameIn(reach.value, view.value?.invoice.accountId) ?? '')
const today = computed(() => stationToday(stationTimezone.value))
/**
 * The day an invoice's payment counts on: the day it was paid, else the invoice's day; an unpaid invoice dated in
 * a financial year that has passed is paid now, so it counts on today.
 */
const budgetDay = computed(() => {
  const paidOn = view.value?.invoice.paidOn
  if (paidOn) return paidOn
  const dated = draft.value?.invoiceDate || view.value?.invoice.invoiceDate || ''
  if (dated === '' || financialYearOf(dated, startMonth.value) < financialYearOf(today.value, startMonth.value)) return today.value
  return dated
})
/** Where the payment code of an incoming invoice is drawn, the station's own or one a partner station shares. */
const codePath = computed(() => view.value && view.value.invoice.direction === InvoiceDirection.INCOMING
  ? source.value.invoicePaymentCodePath(view.value.invoice.id)
  : null)
const payOpen = ref(false)
/** Whether the invoice may carry positions: an outgoing one of the station's own, which it issued. */
const listsPositions = computed(() => source.value.partner === null && view.value?.invoice.direction === InvoiceDirection.OUTGOING)
const listsProcurements = computed(() => source.value.partner === null && isModuleEnabled(StationModule.INVENTORY_PROCUREMENT)
  && (hasPermission(StationPermission.INVENTORY_READ) || hasPermission(StationPermission.INVENTORY_PROCUREMENT)))
const startMonth = ref(1)

/** Reads the invoice again, after it was paid or its payment taken back. */
async function reloadInvoice() {
  show(await source.value.invoice(invoiceId.value))
}
const addingEntry = ref(false)
const offersEntry = computed(() => handles.value && source.value.partner === null && bookkeeperOf.value.length > 0
  && offersAddressBookEntry(view.value?.reading ?? null, counterparties.value))

const funds = ref<FinanceFund[]>([])

function show(loaded: InvoiceView) {
  view.value = loaded
  draft.value = invoiceDraft(loaded.invoice)
  const accountId = loaded.invoice.accountId
  if (accountId === null) funds.value = []
  else void source.value.funds(accountId).then(list => { funds.value = list }, () => { funds.value = [] })
}

const {loading, failure} = useAsyncLoader(async () => {
  const from = source.value
  const [loaded, readables, loadedCategories, yearStart] = await Promise.all([
    from.invoice(invoiceId.value), from.accounts().catch(() => []), from.categories().catch(() => []), from.yearStartMonth().catch(() => 1),
  ])
  startMonth.value = yearStart
  accounts.value = readables
  myFunds.value = from.partner ? [] : await listMyFunds().catch(() => [])
  categories.value = loadedCategories
  show(loaded)
  if (handles.value) {
    const partnerFundOnly = from.partner !== null && readables.some(readable => readable.fundId != null)
    const [loadedMembers, loadedEntries] = partnerFundOnly
      ? [[], []]
      : await Promise.all([from.members().catch(() => []), from.counterparties().catch(() => [])])
    members.value = loadedMembers
    counterparties.value = loadedEntries
  }
})

const STATE_MOVED = 'FI-067'

const acting = useAsyncAction(async (step: () => Promise<InvoiceView>) => {
  show(await step())
})

/**
 * Runs a step on the invoice. Where it was refused because the invoice moved on in the meantime, the
 * invoice is read again, so the page shows where it stands now; the refusal stays shown.
 */
async function act(step: () => Promise<InvoiceView>) {
  await acting.run(step)
  if (acting.failure.value?.code === STATE_MOVED) await source.value.invoice(invoiceId.value).then(show).catch(() => undefined)
}

function save() {
  const current = draft.value
  if (current) void act(() => source.value.updateInvoice(invoiceId.value, invoiceRequest(current)))
}

function approve() {
  const current = draft.value
  if (current) void act(async () => {
    await source.value.updateInvoice(invoiceId.value, invoiceRequest(current))
    return source.value.approveInvoice(invoiceId.value)
  })
}

/**
 * Takes a new address book entry in, and makes it the invoice's payee where the invoice is still in the inbox
 * or open and names nobody yet. The payee is set on the stored invoice, so changes still being typed are
 * neither saved nor lost: the form keeps them and shows the new payee.
 */
async function entryAdded(entry: Counterparty) {
  counterparties.value = [...counterparties.value, entry]
  const current = view.value
  if (!current || current.invoice.counterpartyId !== null || current.invoice.memberId !== null) return
  if (current.invoice.status !== InvoiceStatus.INBOX && current.invoice.status !== InvoiceStatus.OPEN) return
  const payee = {payeeKind: 'COUNTERPARTY' as const, counterpartyId: entry.id, memberId: null, payeeName: ''}
  const typed = draft.value
  await act(() => source.value.updateInvoice(current.invoice.id, invoiceRequest({...invoiceDraft(current.invoice), ...payee})))
  if (typed && !acting.failure.value) draft.value = {...typed, ...payee}
}

function cancel(cancelled: boolean) {
  void act(() => source.value.setInvoiceCancelled(invoiceId.value, cancelled))
}

const {show: removeOpen, requestDelete, confirm: confirmRemove, failure: removeFailure} = useConfirmDelete<InvoiceView>({
  onDelete: invoice => source.value.removeInvoice(invoice.invoice.id),
  onSuccess: async () => { await router.push(source.value.invoicesHref) },
})
</script>

<template>
  <ViewContent :title="view?.invoice.counterpartyName || view?.title || t('pages.finance-invoice.title')" :subtitle="t('pages.finance-invoice.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="view && draft" class="space-y-4">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <div class="flex items-center gap-1">
            <InvoiceStatusBadge :status="view.invoice.status"/>
            <ChangeHistory v-if="source.partner === null" :subject="ChangeSubject.INVOICE" :subject-id="view.invoice.id"/>
          </div>
          <SecondaryButton :icon="['fas', 'chevron-left']" :to="source.invoicesHref">{{ t('finance.invoices.back') }}</SecondaryButton>
        </div>
        <div class="grid gap-4 lg:grid-cols-2">
          <InvoicePreview v-if="!view.fileWithheld" :view="view" :source="source"/>
          <Alert v-else variant="info" data-testid="finance-invoice-file-withheld">{{ t('finance.invoices.fileWithheld') }}</Alert>
          <div class="space-y-4">
            <InvoiceReadingPanel v-if="view.reading" :reading="view.reading" :invoice="view.invoice" :offers-entry="offersEntry"
                                 @add-entry="addingEntry = true"/>
            <template v-if="handles">
              <InvoiceForm v-model="draft" :source="source" :accounts="accountChoices" :categories="categories" :members="members" :counterparties="counterparties"
                           :current-category="view.invoice.categoryId"/>
              <InvoiceBudgetLine v-if="source.partner === null" :account-id="draft.accountId" :fund-id="draft.fundId" :category-id="draft.categoryId" :day="budgetDay"
                                 :start-month="startMonth"/>
              <Alert v-if="view.invoice.status === InvoiceStatus.INBOX && !approvable" variant="info" data-testid="finance-invoice-incomplete">
                {{ t('finance.invoices.incomplete') }}
              </Alert>
              <InvoicePayment v-if="view.invoice.paidCents > 0" :view="view" :account-name="accountName" :start-month="startMonth"
                              :keeps-books="keepsAccountBooks && !view.invoice.billsDues" :on-undone="reloadInvoice" :source="source"/>
              <FailureAlert :failure="acting.failure.value ?? removeFailure"/>
              <InvoiceActions :status="view.invoice.status" :busy="acting.running.value" :savable="savable" :approvable="approvable" :payable="payable"
                              @save="save" @approve="approve" @cancel="cancel" @remove="requestDelete(view)" @pay="payOpen = true"/>
            </template>
            <template v-else>
              <Alert v-if="view.ownReceipt" variant="info" data-testid="finance-invoice-own-receipt">
                {{ t('finance.reimbursements.ownHandled') }}
              </Alert>
              <InvoicePayment v-if="view.invoice.paidCents > 0" :view="view" :account-name="accountName" :start-month="startMonth"
                              :keeps-books="keepsAccountBooks && !view.invoice.billsDues" :on-undone="reloadInvoice" :source="source"/>
              <InvoiceFacts :invoice="view.invoice" :categories="categories" :accounts="accounts" :funds="funds"/>
              <InvoiceBudgetLine v-if="source.partner === null" :account-id="view.invoice.accountId" :fund-id="view.invoice.fundId" :category-id="view.invoice.categoryId"
                                 :day="budgetDay" :start-month="startMonth"/>
            </template>
            <InvoicePositionsPanel v-if="listsPositions" :invoice-id="view.invoice.id"/>
            <InvoiceProcurements v-if="listsProcurements" :invoice-id="view.invoice.id"/>
          </div>
        </div>
      </div>
    </AsyncSection>
    <PayClaimDialog v-if="view && view.invoice.accountId !== null" v-model="payOpen" :account-id="view.invoice.accountId" :claim-id="view.invoice.claimId"
                    :open-cents="Math.max(0, (view.invoice.amountCents ?? 0) - view.invoice.paidCents)" :partly-paid="view.invoice.paidCents > 0" :purpose="view.invoice.invoiceNumber" :hint="t('finance.payment.hint')" :today="today"
                    :on-paid="reloadInvoice" :source="source" :code-path="codePath"/>
    <CounterpartyDialog v-if="view?.reading && offersEntry" v-model="addingEntry" :entry="null" :prefill="readingEntry(view.reading)" :on-saved="entryAdded"/>
    <ConfirmDeleteModal v-model="removeOpen" :message="t('finance.invoices.removeConfirm')" confirm-test-id="finance-invoice-remove-confirm"
                        @confirm="confirmRemove"/>
  </ViewContent>
</template>
