/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {InvoiceDirection, TemplateFinanceKind, type Counterparty, type FinanceAccount, type FinanceCategory, type MemberCompletion} from '@/api/generated/schema'
import {issueFinanceInvoice} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import FundSelect from '@/components/finance/FundSelect.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import RecipientFields from '@/components/finance/RecipientFields.vue'
import {emptyRecipient, recipientChosen, recipientRequest, type RecipientDraft} from '@/components/finance/financeDocuments'
import {invoiceCategories} from '@/components/finance/invoices'
import InvoicePositionsField from './InvoicePositionsField.vue'
import InvoiceVatHint from './InvoiceVatHint.vue'
import {emptyPosition, positionComplete, positionRequests, type PositionDraft} from './invoicePositions'
import {useInvoiceHolder} from './useInvoiceHolder'
import FinanceTemplateHint from '@/components/finance/FinanceTemplateHint.vue'
import {useDialogForm} from '@/composables/useDialogForm'

/**
 * Writes an invoice from the station's invoice template, which is shown, or shown missing, up front: to whom, what it
 * charges as positions with quantity, unit and net unit price, paid into which account and booked on which category of
 * income once paid, what the transfer quotes as purpose, issued and due on which day. A holder liable to VAT sets a
 * rate per position; one that is not charges none and prints its VAT note, which it needs entered first. The total is
 * shown as the server works it out. The invoice takes the next number of the holder's invoices and stays open on the
 * account until a booking settles it.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** The accounts the reader keeps the books of. */
  accounts: readonly FinanceAccount[]
  categories: readonly FinanceCategory[]
  members: readonly MemberCompletion[]
  counterparties: readonly Counterparty[]
  today: string
  onIssued: () => Promise<void> | void
}>()

const {t} = useI18n()
const accountId = ref<number | null>(null)
const fundId = ref<number | null>(null)
const categoryId = ref<number | null>(null)
const recipient = ref<RecipientDraft>(emptyRecipient())
const positions = ref<PositionDraft[]>([emptyPosition(1)])
const purpose = ref('')
const issuedOn = ref('')
const dueDate = ref('')
const templateMissing = ref(false)

const accountChoices = computed(() => props.accounts.filter(account => !account.archived))
const categoryChoices = computed(() => invoiceCategories(props.categories, InvoiceDirection.OUTGOING, null))
const {holder, vatLiable} = useInvoiceHolder(() => props.accounts, accountId, fundId)
const noteMissing = computed(() => holder.value !== null && !holder.value.vatLiable && !holder.value.vatNote)
const ready = computed(() => accountId.value !== null && categoryId.value !== null
  && recipientChosen(recipient.value) && positions.value.every(positionComplete) && issuedOn.value !== ''
  && !templateMissing.value && !noteMissing.value)

function idOf(value: string | number | null | undefined): number | null {
  return value === null || value === undefined || value === '' ? null : Number(value)
}

const accountValue = computed({get: () => accountId.value, set: value => { accountId.value = idOf(value) }})
const categoryValue = computed({get: () => categoryId.value, set: value => { categoryId.value = idOf(value) }})

const {running, failure, run: issue} = useDialogForm(open, () => {
  const [only] = accountChoices.value
  accountId.value = only && accountChoices.value.length === 1 ? only.id : null
  categoryId.value = null
  fundId.value = null
  recipient.value = emptyRecipient()
  positions.value = [emptyPosition(1)]
  purpose.value = ''
  issuedOn.value = props.today
  dueDate.value = ''
}, async () => {
  if (accountId.value === null) return false
  await issueFinanceInvoice({
    accountId: accountId.value,
    categoryId: categoryId.value,
    recipient: recipientRequest(recipient.value),
    positions: positionRequests(positions.value, vatLiable.value),
    purpose: purpose.value.trim(),
    issuedOn: issuedOn.value,
    dueDate: dueDate.value || null,
    fundId: fundId.value,
  })
}, () => props.onIssued())
</script>

<template>
  <FormDialog v-model="open" size="lg" :title="t('finance.documents.issueInvoice')" :submit-label="t('finance.documents.issue')"
              :submit-icon="['fas', 'file-invoice-dollar']" :failure="failure" :running="running" :disabled="!ready"
              submit-testid="finance-document-issue" @submit="issue">
    <FinanceTemplateHint :kind="TemplateFinanceKind.INVOICE" @missing="missing => templateMissing = missing"/>
    <RecipientFields v-model="recipient" :members="members" :counterparties="counterparties"/>
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.invoices.account')">
        <SelectInput v-model="accountValue" data-testid="finance-document-account">
          <option :value="null" disabled>{{ t('finance.bookings.pickAccount') }}</option>
          <option v-for="account in accountChoices" :key="account.id" :value="account.id">{{ account.name }}</option>
        </SelectInput>
      </LabelledField>
      <FundSelect v-model="fundId" :account-id="accountId" kept-only test-id="finance-document-fund"/>
      <LabelledField :label="t('finance.bookings.category')">
        <SelectInput v-model="categoryValue" data-testid="finance-document-category">
          <option :value="null" disabled>{{ t('finance.budgets.pickCategory') }}</option>
          <option v-for="choice in categoryChoices" :key="choice.id" :value="choice.id">{{ choice.label }}</option>
        </SelectInput>
      </LabelledField>
      <LabelledField :label="t('finance.documents.purpose')" hint>
        <TextInput v-model="purpose" maxlength="200" data-testid="finance-document-purpose"/>
      </LabelledField>
      <LabelledField :label="t('finance.documents.issuedOn')">
        <DateInput v-model="issuedOn" data-testid="finance-document-issued-on"/>
      </LabelledField>
      <LabelledField :label="t('finance.documents.dueDate')" hint>
        <DateInput v-model="dueDate" data-testid="finance-document-due"/>
      </LabelledField>
    </div>
    <InvoiceVatHint :holder="holder"/>
    <InvoicePositionsField v-model="positions" :vat-liable="vatLiable"/>
  </FormDialog>
</template>
