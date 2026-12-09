/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, nextTick, ref, watch} from 'vue'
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
import {bookableAccounts, booksOn, wholeBookkeeping, type FinanceReachView} from '@/components/finance/reach'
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
    type FinanceFund,
    type FinanceYearState,
    type InvoiceView,
    type MemberCompletion,
    type ReadableAccount,
    type ReadableFund,
    type ReportableHolder,
} from '@/api/generated/schema'
import {issueDonationReceipt, listMyFunds, listReadableAccounts, listReportableHolders} from '@/api/finance'
import TabBar from '@/components/navigation/TabBar.vue'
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
import OpenClaims from './accountview/OpenClaims.vue'
import AccountStatements from './accountview/AccountStatements.vue'
import StatementUploadDialog from './accountview/StatementUploadDialog.vue'
import AccountActivity from './accountview/AccountActivity.vue'
import DeletedBookings from './accountview/DeletedBookings.vue'
import PartnerPayees from './accountview/PartnerPayees.vue'
import PartnerDocuments from './accountview/PartnerDocuments.vue'
import InvoiceUpload from './invoicesview/InvoiceUpload.vue'
import SummaryCards from './accountview/SummaryCards.vue'
import TransferDialog from './accountview/TransferDialog.vue'
import YearClosePanel from './accountview/YearClosePanel.vue'
import MoveToFundDialog from './accountview/MoveToFundDialog.vue'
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
 *
 * <p>An account with more than one fund shows a tab per fund beside the whole account; each fund's figures and
 * bookings are its own, and whoever keeps the books of the whole account moves bookings between funds. Whoever reads
 * or books one fund only sees that fund, without statements, open invoices, the year's close or the account's start.
 * A partner station that one fund is shared with sees it the same way.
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
const routeFundId = computed(() => {
  const fund = Number(route.query?.fund)
  return Number.isInteger(fund) && fund > 0 ? fund : null
})
const funds = ref<FinanceFund[]>([])
const myFunds = ref<ReadableFund[]>([])
const keptElsewhere = ref<ReadableFund[]>([])
const fundOnly = ref(false)
const selectedFund = ref<number | null>(null)
const fundTab = computed({
  get: () => selectedFund.value === null ? 'all' : String(selectedFund.value),
  set: (key: string) => { selectedFund.value = key === 'all' ? null : Number(key) },
})
const severalFunds = computed(() => funds.value.length > 1)
const fundTabs = computed(() => fundOnly.value || severalFunds.value ? [
  ...(fundOnly.value ? [] : [{key: 'all', label: t('finance.funds.whole')}]),
  ...funds.value.map(fund => ({key: String(fund.id), label: fund.archived ? t('finance.funds.archivedName', {name: fund.name}) : fund.name})),
] : [])
const keepsWhole = computed(() => wholeBookkeeping(reach.value).length > 0 && !fundOnly.value)
const bookableFunds = computed(() => fundOnly.value ? [] : funds.value.filter(fund => booksOn(reach.value, accountId.value, fund.id)))
const today = computed(() => stationToday(stationTimezone.value))

const readable = ref<ReadableAccount | null>(null)
const startMonth = ref(1)
const categories = ref<FinanceCategory[]>([])
const members = ref<MemberCompletion[]>([])
const counterparties = ref<Counterparty[]>([])
const targets = ref<FinanceAccount[]>([])
const year = ref<number | null>(yearOfRoute())
const highlightedBooking = computed(() => {
  const booking = Number(route.query?.booking)
  return Number.isInteger(booking) && booking > 0 ? booking : null
})

/** The financial year the address names, as a link to a booking does, or null for the current one. */
function yearOfRoute(): number | null {
  const named = Number(route.query?.year)
  return Number.isInteger(named) && named > 1900 ? named : null
}
const summary = ref<AccountSummary | null>(null)
const bookings = ref<BookingLine[]>([])
const yearState = ref<FinanceYearState | null>(null)
const reportableHolders = ref<ReportableHolder[]>([])
/** The holder of the account or of the fund shown, where the reader may draw its year report. */
const shownHolder = computed(() => {
  const holderId = funds.value.find(fund => fund.id === selectedFund.value)?.holderId ?? readable.value?.account.holderId
  return reportableHolders.value.find(holder => holder.id === holderId) ?? null
})
/** Whether the year panel shows: with the account's year, or for a reader of one fund here with its reports alone. */
const showsYear = computed(() => yearState.value !== null || (fundOnly.value && source.value.partner === null))
const {hasPermission, isModuleEnabled} = usePermissions()
const managesFinances = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))

const accountId = computed(() => readable.value?.account.id ?? routeAccountId.value)
const reach = computed<FinanceReachView>(() => ({accounts: readable.value ? [readable.value] : [], funds: myFunds.value}))
const keepsBooks = computed(() => booksOn(reach.value, accountId.value, selectedFund.value))
const archived = computed(() => readable.value?.account.archived === true)
const canRemove = computed(() => keepsBooks.value && summary.value?.closed === false)
const canBook = computed(() => canRemove.value && !archived.value)
const firstYear = computed(() => summary.value?.openingOn ? financialYearOf(summary.value.openingOn, startMonth.value) : null)

const {loading, failure} = useAsyncLoader(async () => {
  const from = source.value
  const [account, yearStart, loadedCategories] = await Promise.all([
    from.account(routeAccountId.value, routeFundId.value), from.yearStartMonth(), from.categories(),
  ])
  readable.value = account
  const [wholeFunds, mine, holders] = await Promise.all([
    from.funds(routeAccountId.value).then(list => ({list, whole: true}), () => ({list: [] as FinanceFund[], whole: false})),
    from.partner ? Promise.resolve([]) : listMyFunds().catch(() => []),
    from.partner ? Promise.resolve([]) : listReportableHolders().catch(() => []),
  ])
  reportableHolders.value = holders
  myFunds.value = mine.filter(entry => entry.account.id === routeAccountId.value)
  keptElsewhere.value = mine.filter(entry => entry.account.id !== routeAccountId.value
      && entry.access === AccountAccess.BOOKKEEPER && !entry.fund.archived)
  fundOnly.value = !wholeFunds.whole || (from.partner !== null && account.fundId != null)
  funds.value = wholeFunds.whole ? wholeFunds.list : myFunds.value.map(entry => entry.fund)
  selectedFund.value = account.fundId ?? null
  startMonth.value = yearStart
  categories.value = loadedCategories
  if (bookableAccounts(reach.value).length > 0) {
    const whole = keepsWhole.value
    const partnerFundOnly = from.partner !== null && account.fundId != null
    const [loadedMembers, loadedEntries, readables] = await Promise.all([
      partnerFundOnly ? Promise.resolve([]) : from.members().catch(() => []),
      partnerFundOnly ? Promise.resolve([]) : from.counterparties().catch(() => []),
      from.transfers && whole ? listReadableAccounts().catch(() => []) : Promise.resolve([]),
    ])
    members.value = loadedMembers
    counterparties.value = loadedEntries
    targets.value = whole ? bookableAccounts({accounts: readables, funds: keptElsewhere.value}) : []
  }
  await loadYear()
})

const yearLoad = useAsyncLoader(async isCurrent => {
  await loadYearInto(isCurrent)
}, {autoLoad: false})

async function loadYearInto(isCurrent: () => boolean) {
  const [loadedSummary, loadedBookings] = await Promise.all([
    source.value.summary(accountId.value, year.value, selectedFund.value), source.value.bookings(accountId.value, year.value, selectedFund.value),
  ])
  if (!isCurrent()) return
  const loadedState = fundOnly.value ? null : await source.value.yearState(accountId.value, loadedSummary.year)
  if (!isCurrent()) return
  summary.value = loadedSummary
  bookings.value = loadedBookings
  yearState.value = loadedState
  year.value = loadedSummary.year
}

async function loadYear() {
  await loadYearInto(() => true)
}

/** Scrolls once to the booking the address names, as soon as it is on the page. */
let bookingRevealed = false
function revealBooking() {
  const booking = highlightedBooking.value
  if (bookingRevealed || booking === null || loading.value) return
  const element = document.getElementById(`booking-${booking}`)
  if (!element) return
  bookingRevealed = true
  element.scrollIntoView?.({behavior: 'smooth', block: 'center'})
}
watch([bookings, loading], revealBooking, {flush: 'post'})

/**
 * Follows a new address on the same account, as the quick search opens another booking: the fund and the year it
 * names are loaded and the booking it names is scrolled to once it is on the page.
 */
watch(() => [route.query?.year, route.query?.booking, route.query?.fund], () => {
  bookingRevealed = false
  if (routeFundId.value !== null && routeFundId.value !== selectedFund.value) selectedFund.value = routeFundId.value
  const named = yearOfRoute()
  if (named !== null && named !== year.value) {
    year.value = named
    return
  }
  void nextTick(revealBooking)
})

watch(year, (next, previous) => { if (previous !== null && next !== summary.value?.year) void yearLoad.reload() })
watch(selectedFund, (next, previous) => { if (summary.value && next !== previous) void yearLoad.reload() })

const moveOpen = ref(false)
const moving = ref<BookingLine | null>(null)

function askMove(line: BookingLine) {
  moving.value = line
  moveOpen.value = true
}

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
    address: options.address, email: options.email, guardianId: options.guardianId,
  })
}

const receiptDonor = computed(() => {
  const booking = receiptFor.value?.booking
  return booking?.memberId ? {id: booking.memberId, name: booking.counterpartyName} : null
})

const openingCents = computed(() => selectedFund.value === null ? summary.value?.openingBalanceCents ?? null : null)

const table = useDataTable<BookingLine>({
  id: 'finance-bookings',
  rows: bookings,
  columns: computed(() => bookingColumns(t, categories.value, selectedFund.value === null ? funds.value : [])),
  rowKey: line => line.booking.id,
  sort: {key: 'number', direction: 'desc'},
})
</script>

<template>
  <ViewContent :title="readable?.account.name ?? t('pages.finance-account.title')" :subtitle="t('pages.finance-account.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="readable && summary && year !== null" class="space-y-4">
        <AccountHeader :readable="readable" :opening-on="summary.openingOn"/>
        <TabBar v-if="fundTabs.length > 1" v-model="fundTab" :tabs="fundTabs" data-testid="finance-account-funds"/>
        <div class="flex flex-wrap items-center justify-between gap-3">
          <YearStepper v-model="year" :start-month="startMonth" :span="summary" :first-year="firstYear"/>
          <AccountActions v-if="keepsBooks" :editable="canBook" :archived="archived" :transfers="source.transfers && keepsWhole" :whole="keepsWhole" :whole-shown="selectedFund === null" @book="edit(null)"
                          @transfer="transfer" @statement="statementOpen = true" @opening="openingOpen = true"/>
        </div>
        <Alert v-if="keepsBooks && archived" variant="info" data-testid="finance-account-archived-hint">{{ t('finance.bookings.archivedHint') }}</Alert>
        <FailureAlert :failure="yearLoad.failure.value ?? removeFailure"/>
        <Alert v-if="shared" variant="info" data-testid="finance-account-shared-hint">{{ t('finance.federation.sharedHint') }}</Alert>
        <SummaryCards :summary="summary"/>
        <YearClosePanel v-if="showsYear && summary" :fund="funds.find(fund => fund.id === selectedFund) ?? null" :account-id="readable.account.id" :account-name="readable.account.name"
                        :state="yearState" :year="summary.year" :holder="shownHolder" :keeps-books="keepsWhole" :manages-finances="managesFinances && !shared" :on-changed="yearLoad.reload" :source="source"/>
        <AccountStatements v-if="keepsWhole" :account-id="readable.account.id" :source="source"/>
        <OpenClaims :key="selectedFund ?? 'all'" :account-id="readable.account.id" :fund-id="selectedFund" :today="today"
                    :on-changed="yearLoad.reload" :source="source"/>
        <AccountActivity v-if="!shared" :account-id="readable.account.id" :fund-id="selectedFund"/>
        <InvoiceUpload v-if="shared && keepsBooks" :source="source" :on-uploaded="openUploaded"/>
        <PartnerDocuments v-if="source.partner && keepsBooks && !fundOnly" :partner="source.partner"/>
        <PartnerPayees v-if="shared && keepsBooks" :source="source" :counterparties="counterparties" :members="members"/>
        <BookingTable :table="table" :history="!shared" :source="source" :statements-reachable="keepsWhole" :highlighted="highlightedBooking"
                      @edit="edit" @remove="requestDelete" @receipt="askReceipt" @move="askMove"/>
        <DeletedBookings v-if="!shared && year !== null" :account-id="readable.account.id" :fund-id="selectedFund" :year="year" :timezone="stationTimezone"
                         :version="bookings"/>
      </div>
    </AsyncSection>
    <template v-if="readable && keepsBooks">
      <BookingDialog v-model="bookingOpen" :source="source" :account-id="readable.account.id" :line="editing" :categories="categories" :members="members"
                     :counterparties="counterparties" :today="today" :on-saved="yearLoad.reload" :funds="bookableFunds" :fund-id="selectedFund"
                     :statements-reachable="keepsWhole"/>
      <MoveToFundDialog v-if="keepsWhole && severalFunds" v-model="moveOpen" :account-id="readable.account.id" :line="moving" :funds="funds"
                        :on-moved="yearLoad.reload"/>
      <TransferDialog v-if="source.transfers && keepsWhole" v-model="transferOpen" :account="readable.account" :line="editing" :targets="targets" :today="today"
                      :on-saved="yearLoad.reload" :funds="funds" :fund-id="selectedFund"
                      :kept-funds="keptElsewhere"/>
      <StatementUploadDialog v-model="statementOpen" :account-id="readable.account.id" :source="source"/>
      <IssueDocumentDialog v-model="receiptOpen" :kind="FinanceDocumentKind.DONATION_RECEIPT" :title="t('finance.documents.issueReceipt')"
                           :summary="receiptSummary" :donor-member="receiptDonor" :today="today" :issue="issueReceipt" :on-issued="yearLoad.reload"/>
      <OpeningDialog v-model="openingOpen" :several-funds="severalFunds" :source="source" :account-id="readable.account.id" :opening-on="summary?.openingOn ?? null" :opening-cents="openingCents"
                     :on-saved="yearLoad.reload"/>
    </template>
    <ConfirmDeleteModal v-model="removeOpen"
                        :message="removing?.booking.transfer ? t('finance.bookings.removeTransferConfirm', {number: removing.reference}) : t('finance.bookings.removeConfirm', {number: removing?.reference ?? ''})"
                        confirm-test-id="finance-booking-remove-confirm" @confirm="confirmRemove"/>
  </ViewContent>
</template>
