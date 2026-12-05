/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import YearStepper from '@/components/finance/YearStepper.vue'
import IssueDocumentDialog, {type IssueOptions} from '@/components/finance/IssueDocumentDialog.vue'
import {formatCents} from '@/components/finance/money'
import {
    AccountAccess,
    StationModule,
    StationPermission,
    FinanceDocumentKind,
    type AccountSummary,
    type BookingLine,
    type Counterparty,
    type FinanceAccount,
    type FinanceCategory,
    type FinanceYearState,
    type InvoiceView,
    type MemberCompletion,
    type ReadableAccount,
} from '@/api/generated/schema'
import {issueDonationReceipt, listReadableAccounts, listReceiptHolders} from '@/api/finance'
import {localFinanceSource, partnerFinanceSource} from '@/components/finance/financeSource'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {useDataTable} from '@/composables/useDataTable'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import {financialYearOf} from '@/components/finance/financialYear'
import {bookingColumns} from './accountview/bookings'
import AccountActions from './accountview/AccountActions.vue'
import AccountHeader from './accountview/AccountHeader.vue'
import BookingDialog from './accountview/BookingDialog.vue'
import BookingTable from './accountview/BookingTable.vue'
import OpeningDialog from './accountview/OpeningDialog.vue'
import OpenInvoices from './accountview/OpenInvoices.vue'
import OpenStatements from './accountview/OpenStatements.vue'
import StatementUploadDialog from './accountview/StatementUploadDialog.vue'
import PartnerActivity from './accountview/PartnerActivity.vue'
import PartnerPayees from './accountview/PartnerPayees.vue'
import PartnerDues from './accountview/PartnerDues.vue'
import PartnerDocuments from './accountview/PartnerDocuments.vue'
import InvoiceUpload from './invoicesview/InvoiceUpload.vue'
import SummaryCards from './accountview/SummaryCards.vue'
import TransferDialog from './accountview/TransferDialog.vue'
import YearClosePanel from './accountview/YearClosePanel.vue'
import {usePermissions} from '@/composables/usePermissions'

/**
 * One account for whoever reads it: what it is, what it held and took in a financial year, and every booking of
 * that year, with the invoices waiting to be paid on it. Whoever keeps its books also books money in and out,
 * moves money to another account they keep the books of, changes and deletes bookings, reads bank statements and
 * returns to those still under review, and sets the day the books start. A closed year takes no changes, so its
 * actions stay away; an archived account takes no new or changed bookings and no statement, but a booking can
 * still be deleted. The years go back no further than the one the books start in. Below the figures stands the
 * close of the year with its report for the cash auditors. A donation offers a receipt only where the account's
 * holder may issue receipts.
 */
const {t} = useI18n()
const route = useRoute()
const {stationTimezone} = useSession()
const source = computed(() => route.params.stationUid
  ? partnerFinanceSource(String(route.params.stationUid), String(route.params.accountUid))
  : localFinanceSource())
const shared = computed(() => source.value.partner !== null)
const router = useRouter()

async function openUploaded(uploaded: InvoiceView[]) {
  const first = uploaded[0]
  if (first) await router.push(source.value.invoiceHref(first.invoice.id))
}
const routeAccountId = computed(() => Number(route.params.id))
const today = computed(() => stationToday(stationTimezone.value))

const readable = ref<ReadableAccount | null>(null)
const startMonth = ref(1)
const categories = ref<FinanceCategory[]>([])
const members = ref<MemberCompletion[]>([])
const counterparties = ref<Counterparty[]>([])
const targets = ref<FinanceAccount[]>([])
const receiptsAllowed = ref(false)
const year = ref<number | null>(null)
const summary = ref<AccountSummary | null>(null)
const bookings = ref<BookingLine[]>([])
const yearState = ref<FinanceYearState | null>(null)
const {hasPermission, isModuleEnabled} = usePermissions()
const managesFinances = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))

const accountId = computed(() => readable.value?.account.id ?? routeAccountId.value)
const keepsBooks = computed(() => readable.value?.access === AccountAccess.BOOKKEEPER)
const archived = computed(() => readable.value?.account.archived === true)
const canRemove = computed(() => keepsBooks.value && summary.value?.closed === false)
const canBook = computed(() => canRemove.value && !archived.value)
const firstYear = computed(() => summary.value?.openingOn ? financialYearOf(summary.value.openingOn, startMonth.value) : null)

const {loading, failure} = useAsyncLoader(async () => {
  const from = source.value
  const [account, yearStart, loadedCategories] = await Promise.all([from.account(routeAccountId.value), from.yearStartMonth(), from.categories()])
  readable.value = account
  startMonth.value = yearStart
  categories.value = loadedCategories
  if (account.access === AccountAccess.BOOKKEEPER) {
    const [loadedMembers, loadedEntries, readables, receiptHolders] = await Promise.all([
      from.members().catch(() => []),
      from.counterparties().catch(() => []),
      from.transfers ? listReadableAccounts().catch(() => []) : Promise.resolve([]),
      from.partner ? Promise.resolve([]) : listReceiptHolders().catch(() => []),
    ])
    receiptsAllowed.value = receiptHolders.some(holder => holder.id === account.account.holderId)
    members.value = loadedMembers
    counterparties.value = loadedEntries
    targets.value = readables.filter(entry => entry.access === AccountAccess.BOOKKEEPER).map(entry => entry.account)
  }
  await loadYear()
})

const yearLoad = useAsyncLoader(async isCurrent => {
  await loadYearInto(isCurrent)
}, {autoLoad: false})

async function loadYearInto(isCurrent: () => boolean) {
  const [loadedSummary, loadedBookings] = await Promise.all([
    source.value.summary(accountId.value, year.value), source.value.bookings(accountId.value, year.value),
  ])
  if (!isCurrent()) return
  const loadedState = await source.value.yearState(accountId.value, loadedSummary.year)
  if (!isCurrent()) return
  summary.value = loadedSummary
  bookings.value = loadedBookings
  yearState.value = loadedState
  year.value = loadedSummary.year
}

async function loadYear() {
  await loadYearInto(() => true)
}

watch(year, (next, previous) => { if (previous !== null && next !== summary.value?.year) void yearLoad.reload() })

const bookingOpen = ref(false)
const transferOpen = ref(false)
const openingOpen = ref(false)
const statementOpen = ref(false)
const editing = ref<BookingLine | null>(null)

function edit(line: BookingLine | null) {
  editing.value = line
  if (line?.booking.transfer) transferOpen.value = true
  else bookingOpen.value = true
}

function transfer() {
  editing.value = null
  transferOpen.value = true
}

const {show: removeOpen, target: removing, requestDelete, confirm: confirmRemove, failure: removeFailure} = useConfirmDelete<BookingLine>({
  onDelete: line => source.value.removeBooking(line.booking.id),
  onSuccess: () => yearLoad.reload(),
})

const donationCategories = computed(() => categories.value.filter(category => category.donation).map(category => category.id))
const receiptOpen = ref(false)
const receiptFor = ref<BookingLine | null>(null)
const receiptSummary = computed(() => receiptFor.value
  ? t('finance.documents.receiptSummary', {name: receiptFor.value.booking.counterpartyName, amount: formatCents(receiptFor.value.booking.amountCents)})
  : '')

function askReceipt(line: BookingLine) {
  receiptFor.value = line
  receiptOpen.value = true
}

async function issueReceipt(options: IssueOptions) {
  if (!receiptFor.value) return
  await issueDonationReceipt(receiptFor.value.booking.id, {
    templateId: options.templateId, issuedOn: options.issuedOn, address: options.address, email: options.email,
    guardianId: options.guardianId,
  })
}

const receiptDonor = computed(() => {
  const booking = receiptFor.value?.booking
  return booking?.memberId ? {id: booking.memberId, name: booking.counterpartyName} : null
})

const openingCents = computed(() => summary.value?.openingOn ? summary.value.openingBalanceCents : null)

const table = useDataTable<BookingLine>({
  id: 'finance-bookings',
  rows: bookings,
  columns: computed(() => bookingColumns(t, categories.value)),
  rowKey: line => line.booking.id,
  sort: {key: 'number', direction: 'desc'},
})
</script>

<template>
  <ViewContent :title="readable?.account.name ?? t('pages.finance-account.title')" :subtitle="t('pages.finance-account.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="readable && summary && year !== null" class="space-y-4">
        <AccountHeader :readable="readable" :opening-on="summary.openingOn"/>
        <div class="flex flex-wrap items-center justify-between gap-3">
          <YearStepper v-model="year" :start-month="startMonth" :span="summary" :first-year="firstYear"/>
          <AccountActions v-if="keepsBooks" :editable="canBook" :archived="archived" :transfers="source.transfers" @book="edit(null)"
                          @transfer="transfer" @statement="statementOpen = true" @opening="openingOpen = true"/>
        </div>
        <Alert v-if="keepsBooks && archived" variant="info" data-testid="finance-account-archived-hint">{{ t('finance.bookings.archivedHint') }}</Alert>
        <FailureAlert :failure="yearLoad.failure.value ?? removeFailure"/>
        <Alert v-if="shared" variant="info" data-testid="finance-account-shared-hint">{{ t('finance.federation.sharedHint') }}</Alert>
        <SummaryCards :summary="summary"/>
        <YearClosePanel v-if="yearState" :account-id="readable.account.id" :account-name="readable.account.name" :state="yearState"
                        :keeps-books="keepsBooks" :manages-finances="managesFinances && !shared" :on-changed="yearLoad.reload" :source="source"/>
        <OpenStatements v-if="keepsBooks" :account-id="readable.account.id" :source="source"/>
        <OpenInvoices :account-id="readable.account.id" :today="today" :source="source"/>
        <PartnerActivity v-if="!shared" :account-id="readable.account.id"/>
        <InvoiceUpload v-if="shared && keepsBooks" :source="source" :on-uploaded="openUploaded"/>
        <PartnerDues v-if="source.partner && keepsBooks" :source="source" :partner="source.partner" :account-id="readable.account.id" :today="today" :on-changed="yearLoad.reload"/>
        <PartnerDocuments v-if="source.partner && keepsBooks" :partner="source.partner"/>
        <PartnerPayees v-if="shared && keepsBooks" :source="source" :counterparties="counterparties" :members="members"/>
        <BookingTable :table="table" :invoice-href="source.invoiceHref" :transfers="source.transfers" :can-edit="canBook" :can-remove="canRemove"
                      :donation-categories="keepsBooks && receiptsAllowed ? donationCategories : []" @edit="edit" @remove="requestDelete" @receipt="askReceipt"/>
      </div>
    </AsyncSection>
    <template v-if="readable && keepsBooks">
      <BookingDialog v-model="bookingOpen" :source="source" :account-id="readable.account.id" :line="editing" :categories="categories" :members="members"
                     :counterparties="counterparties" :today="today" :on-saved="yearLoad.reload"/>
      <TransferDialog v-if="source.transfers" v-model="transferOpen" :account="readable.account" :line="editing" :targets="targets" :today="today" :on-saved="yearLoad.reload"/>
      <StatementUploadDialog v-model="statementOpen" :account-id="readable.account.id" :source="source"/>
      <IssueDocumentDialog v-if="receiptsAllowed" v-model="receiptOpen" :kind="FinanceDocumentKind.DONATION_RECEIPT" :title="t('finance.documents.issueReceipt')"
                           :summary="receiptSummary" :donor-member="receiptDonor" :today="today" :issue="issueReceipt" :on-issued="yearLoad.reload"/>
      <OpeningDialog v-model="openingOpen" :source="source" :account-id="readable.account.id" :opening-on="summary?.openingOn ?? null" :opening-cents="openingCents"
                     :on-saved="yearLoad.reload"/>
    </template>
    <ConfirmDeleteModal v-model="removeOpen"
                        :message="removing?.booking.transfer ? t('finance.bookings.removeTransferConfirm', {number: removing.booking.number}) : t('finance.bookings.removeConfirm', {number: removing?.booking.number ?? ''})"
                        confirm-test-id="finance-booking-remove-confirm" @confirm="confirmRemove"/>
  </ViewContent>
</template>
