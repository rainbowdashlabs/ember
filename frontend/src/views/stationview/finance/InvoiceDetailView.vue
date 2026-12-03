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
import InvoiceStatusBadge from '@/components/finance/InvoiceStatusBadge.vue'
import {
  AccountAccess,
  InvoiceStatus,
  StationModule,
  StationPermission,
  type Counterparty,
  type FinanceCategory,
  type InvoiceView,
  type MemberCompletion,
  type ReadableAccount,
} from '@/api/generated/schema'
import {approveInvoice, getFinanceSettings, getInvoice, listCategories, listCounterparties, listReadableAccounts, removeInvoice, setInvoiceCancelled, updateInvoice} from '@/api/finance'
import {listCompletions} from '@/api/stationMembers'
import {invoiceDraft, invoiceProblem, invoiceRequest, mayHandle, readyForApproval, type InvoiceDraft} from '@/components/finance/invoices'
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
import PayInvoiceDialog from './invoicedetailview/PayInvoiceDialog.vue'
import InvoiceReadingPanel from './invoicedetailview/InvoiceReadingPanel.vue'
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

const view = ref<InvoiceView | null>(null)
const draft = ref<InvoiceDraft | null>(null)
const accounts = ref<ReadableAccount[]>([])
const categories = ref<FinanceCategory[]>([])
const members = ref<MemberCompletion[]>([])
const counterparties = ref<Counterparty[]>([])

const managesFinances = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))
const bookkeeperOf = computed(() => accounts.value.filter(readable => readable.access === AccountAccess.BOOKKEEPER).map(readable => readable.account.id))
const handles = computed(() => view.value !== null && !view.value.ownReceipt && mayHandle(view.value.invoice, bookkeeperOf.value, managesFinances.value))
const accountChoices = computed(() => accounts.value
  .filter(readable => readable.account.id === view.value?.invoice.accountId
    || (bookkeeperOf.value.includes(readable.account.id) && !readable.account.archived))
  .map(readable => readable.account))
const approvable = computed(() => draft.value !== null && readyForApproval(draft.value) && bookkeeperOf.value.includes(draft.value.accountId ?? -1))
const savable = computed(() => draft.value !== null && invoiceProblem(draft.value) === null)
const keepsAccountBooks = computed(() => view.value?.invoice.accountId != null && !view.value.ownReceipt
  && bookkeeperOf.value.includes(view.value.invoice.accountId))
const payable = computed(() => view.value?.invoice.status === InvoiceStatus.OPEN && keepsAccountBooks.value)
const accountName = computed(() => accounts.value.find(readable => readable.account.id === view.value?.invoice.accountId)?.account.name ?? '')
const today = computed(() => stationToday(stationTimezone.value))
const payOpen = ref(false)
const startMonth = ref(1)

/** Reads the invoice again, after it was paid or its payment taken back. */
async function reloadInvoice() {
  show(await getInvoice(invoiceId.value))
}
const addingEntry = ref(false)
const offersEntry = computed(() => handles.value && bookkeeperOf.value.length > 0
  && offersAddressBookEntry(view.value?.reading ?? null, counterparties.value))

function show(loaded: InvoiceView) {
  view.value = loaded
  draft.value = invoiceDraft(loaded.invoice)
}

const {loading, failure} = useAsyncLoader(async () => {
  const [loaded, readables, loadedCategories, settings] = await Promise.all([
    getInvoice(invoiceId.value), listReadableAccounts().catch(() => []), listCategories().catch(() => []), getFinanceSettings().catch(() => null),
  ])
  startMonth.value = settings?.yearStartMonth ?? 1
  accounts.value = readables
  categories.value = loadedCategories
  show(loaded)
  if (handles.value) {
    const [loadedMembers, loadedEntries] = await Promise.all([listCompletions().catch(() => []), listCounterparties().catch(() => [])])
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
  if (acting.failure.value?.code === STATE_MOVED) await getInvoice(invoiceId.value).then(show).catch(() => undefined)
}

function save() {
  const current = draft.value
  if (current) void act(() => updateInvoice(invoiceId.value, invoiceRequest(current)))
}

function approve() {
  const current = draft.value
  if (current) void act(async () => {
    await updateInvoice(invoiceId.value, invoiceRequest(current))
    return approveInvoice(invoiceId.value)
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
  await act(() => updateInvoice(current.invoice.id, invoiceRequest({...invoiceDraft(current.invoice), ...payee})))
  if (typed && !acting.failure.value) draft.value = {...typed, ...payee}
}

function cancel(cancelled: boolean) {
  void act(() => setInvoiceCancelled(invoiceId.value, cancelled))
}

const {show: removeOpen, requestDelete, confirm: confirmRemove, failure: removeFailure} = useConfirmDelete<InvoiceView>({
  onDelete: invoice => removeInvoice(invoice.invoice.id),
  onSuccess: async () => { await router.push({name: 'finance-invoices'}) },
})
</script>

<template>
  <ViewContent :title="view?.invoice.counterpartyName || view?.title || t('pages.finance-invoice.title')" :subtitle="t('pages.finance-invoice.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="view && draft" class="space-y-4">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <InvoiceStatusBadge :status="view.invoice.status"/>
          <SecondaryButton :icon="['fas', 'chevron-left']" :to="{name: 'finance-invoices'}">{{ t('finance.invoices.back') }}</SecondaryButton>
        </div>
        <div class="grid gap-4 lg:grid-cols-2">
          <InvoicePreview v-if="!view.fileWithheld" :view="view"/>
          <Alert v-else variant="info" data-testid="finance-invoice-file-withheld">{{ t('finance.invoices.fileWithheld') }}</Alert>
          <div class="space-y-4">
            <InvoiceReadingPanel v-if="view.reading" :reading="view.reading" :invoice="view.invoice" :offers-entry="offersEntry"
                                 @add-entry="addingEntry = true"/>
            <template v-if="handles">
              <InvoiceForm v-model="draft" :accounts="accountChoices" :categories="categories" :members="members" :counterparties="counterparties"
                           :current-category="view.invoice.categoryId"/>
              <Alert v-if="view.invoice.status === InvoiceStatus.INBOX && !approvable" variant="info" data-testid="finance-invoice-incomplete">
                {{ t('finance.invoices.incomplete') }}
              </Alert>
              <FailureAlert :failure="acting.failure.value ?? removeFailure"/>
              <InvoiceActions :status="view.invoice.status" :busy="acting.running.value" :savable="savable" :approvable="approvable" :payable="payable"
                              @save="save" @approve="approve" @cancel="cancel" @remove="requestDelete(view)" @pay="payOpen = true"/>
            </template>
            <template v-else>
              <Alert v-if="view.ownReceipt" variant="info" data-testid="finance-invoice-own-receipt">
                {{ t('finance.reimbursements.ownHandled') }}
              </Alert>
              <InvoicePayment v-if="view.invoice.status === InvoiceStatus.PAID" :view="view" :account-name="accountName" :start-month="startMonth"
                              :keeps-books="keepsAccountBooks" :on-undone="reloadInvoice"/>
              <InvoiceFacts :invoice="view.invoice" :categories="categories" :accounts="accounts"/>
            </template>
          </div>
        </div>
      </div>
    </AsyncSection>
    <PayInvoiceDialog v-if="view" v-model="payOpen" :invoice="view.invoice" :today="today" :on-paid="reloadInvoice"/>
    <CounterpartyDialog v-if="view?.reading" v-model="addingEntry" :entry="null" :prefill="readingEntry(view.reading)" :on-saved="entryAdded"/>
    <ConfirmDeleteModal v-model="removeOpen" :message="t('finance.invoices.removeConfirm')" confirm-test-id="finance-invoice-remove-confirm"
                        @confirm="confirmRemove"/>
  </ViewContent>
</template>
