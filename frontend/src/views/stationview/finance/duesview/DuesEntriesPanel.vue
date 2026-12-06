/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, toRef} from 'vue'
import {useI18n} from 'vue-i18n'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import {FinanceDocumentKind, type FinanceDuesEntry, type FinanceDuesPlan} from '@/api/generated/schema'
import {getFinanceDocumentFile, issueDuesInvoice, removeDuesEntry, unwaiveDues} from '@/api/finance'
import {formatCents} from '@/components/finance/money'
import {duesLeft} from '@/components/finance/dues'
import IssueDocumentDialog, {type IssueOptions} from '@/components/finance/IssueDocumentDialog.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {useDataTable} from '@/composables/useDataTable'
import {saveBlob} from '@/util/saveBlob'
import {duesEntryColumns} from './duesColumns'
import DuesAmountDialog from './DuesAmountDialog.vue'
import DuesEntryTable from './DuesEntryTable.vue'
import DuesPaymentsDialog from './DuesPaymentsDialog.vue'
import PayDuesDialog from './PayDuesDialog.vue'
import WaiveDuesDialog from './WaiveDuesDialog.vue'
import {useDuesDialogs} from './useDuesDialogs'

/**
 * The dues under one plan or one period of a standing fee, with everything a bookkeeper does to them: book a
 * payment, list and undo payments, change an amount, let dues go and take that back, issue and save an invoice, and
 * remove dues nothing was paid on. A period's dues are never removed by hand: its fee's payers decide who owes, and
 * a member who should not pay has their dues let go.
 */
const props = defineProps<{
  plan: FinanceDuesPlan
  entries: FinanceDuesEntry[]
  /** Whether the reader keeps the books of the plan's target. */
  keepsBooks: boolean
  /** Whether the reader keeps the books of a whole own account, who alone issues invoices from templates. */
  keepsWholeOf: (accountId: number | null) => boolean
  startMonth: number
  today: string
  onChanged: () => Promise<void> | void
}>()

const {t} = useI18n()
const period = computed(() => props.plan.feeId !== null)
const {target, payOpen, paymentsOpen, amountOpen, waiveOpen, openFor} = useDuesDialogs()

const table = useDataTable<FinanceDuesEntry>({
  id: 'finance-dues-entries',
  rows: toRef(props, 'entries'),
  columns: computed(() => duesEntryColumns(t, false)),
  rowKey: entry => entry.id,
  sort: {key: 'member', direction: 'asc'},
})

function booksOf(): boolean {
  return props.keepsBooks
}

const unwaiving = useAsyncAction(async (entry: FinanceDuesEntry) => {
  await unwaiveDues(entry.id)
  await props.onChanged()
})

const {show: removeOpen, target: removing, requestDelete: requestRemove, confirm: confirmRemove, failure: removeFailure} =
  useConfirmDelete<FinanceDuesEntry>({
    onDelete: entry => removeDuesEntry(entry.id),
    onSuccess: () => props.onChanged(),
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
</script>

<template>
  <div class="space-y-3">
    <Alert v-if="period && keepsBooks" variant="info" data-testid="finance-dues-period-hint">{{ t('finance.dues.fee.periodHint') }}</Alert>
    <FailureAlert :failure="removeFailure ?? unwaiving.failure.value ?? saveInvoice.failure.value"/>
    <NeutralContainer class="space-y-3">
      <div class="flex justify-end">
        <TableColumnPicker :table="table"/>
      </div>
      <DuesEntryTable :table="table" :today="today" :books-of="booksOf" :keeps-whole="keepsWholeOf" :period="period"
                      :empty-message="t('finance.dues.entriesEmpty')"
                      @pay="entry => openFor(entry, 'pay')" @payments="entry => openFor(entry, 'payments')"
                      @amount="entry => openFor(entry, 'amount')" @waive="entry => openFor(entry, 'waive')"
                      @unwaive="unwaiving.run" @remove="requestRemove" @invoice="askInvoice" @invoice-file="saveInvoice.run"/>
    </NeutralContainer>
    <PayDuesDialog v-model="payOpen" :entry="target" :today="today" :on-paid="onChanged"/>
    <DuesPaymentsDialog v-model="paymentsOpen" :entry="target" :keeps-books="keepsBooks" :start-month="startMonth" :on-changed="onChanged"/>
    <DuesAmountDialog v-model="amountOpen" :entry="target" :on-changed="onChanged"/>
    <IssueDocumentDialog v-model="invoiceOpen" :kind="FinanceDocumentKind.INVOICE" :title="t('finance.dues.issueInvoice')"
                         :summary="invoiceSummary" :today="today" asks-due-date :issue="issueInvoice" :on-issued="onChanged"/>
    <WaiveDuesDialog v-model="waiveOpen" :entry="target" :on-waived="onChanged"/>
    <ConfirmDeleteModal v-model="removeOpen" :message="t('finance.dues.removeEntryConfirm', {member: removing?.memberName ?? ''})"
                        confirm-test-id="finance-dues-remove-confirm" @confirm="confirmRemove"/>
  </div>
</template>
