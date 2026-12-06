/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {FinanceDocumentKind, InvoiceDirection, type Counterparty, type FinanceAccount, type FinanceCategory, type MemberCompletion} from '@/api/generated/schema'
import {issueFinanceInvoice} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import FundSelect from '@/components/finance/FundSelect.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FinanceTemplateSelect from '@/components/finance/FinanceTemplateSelect.vue'
import RecipientFields from '@/components/finance/RecipientFields.vue'
import {emptyRecipient, recipientChosen, recipientRequest, type RecipientDraft} from '@/components/finance/financeDocuments'
import {invoiceCategories} from '@/components/finance/invoices'
import {parseEuro} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * Writes an invoice from an invoice template: to whom, over what amount and what for, paid into which account
 * and booked on which category of income once paid, issued and due on which day. It takes the next number of
 * the account holder's invoices and stays open on the account until a booking settles it.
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
const templateId = ref<number | null>(null)
const accountId = ref<number | null>(null)
const fundId = ref<number | null>(null)
const categoryId = ref<number | null>(null)
const recipient = ref<RecipientDraft>(emptyRecipient())
const amount = ref('')
const purpose = ref('')
const issuedOn = ref('')
const dueDate = ref('')

const accountChoices = computed(() => props.accounts.filter(account => !account.archived))
const categoryChoices = computed(() => invoiceCategories(props.categories, InvoiceDirection.OUTGOING, null))
const cents = computed(() => parseEuro(amount.value))
const ready = computed(() => templateId.value !== null && accountId.value !== null && categoryId.value !== null
  && recipientChosen(recipient.value) && cents.value !== null && cents.value > 0 && issuedOn.value !== '')

function idOf(value: string | number | null | undefined): number | null {
  return value === null || value === undefined || value === '' ? null : Number(value)
}

const accountValue = computed({get: () => accountId.value, set: value => { accountId.value = idOf(value) }})
const categoryValue = computed({get: () => categoryId.value, set: value => { categoryId.value = idOf(value) }})

const {running, failure, run: issue, clearError} = useAsyncAction(async () => {
  if (templateId.value === null || accountId.value === null || cents.value === null) return
  await issueFinanceInvoice({
    templateId: templateId.value,
    accountId: accountId.value,
    categoryId: categoryId.value,
    recipient: recipientRequest(recipient.value),
    amountCents: cents.value,
    purpose: purpose.value.trim(),
    issuedOn: issuedOn.value,
    dueDate: dueDate.value || null,
    fundId: fundId.value,
  })
  open.value = false
  await props.onIssued()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  const [only] = accountChoices.value
  accountId.value = only && accountChoices.value.length === 1 ? only.id : null
  categoryId.value = null
  recipient.value = emptyRecipient()
  amount.value = ''
  purpose.value = ''
  issuedOn.value = props.today
  dueDate.value = ''
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4">
      <SubHeader>{{ t('finance.documents.issueInvoice') }}</SubHeader>
      <FinanceTemplateSelect v-model="templateId" :kind="FinanceDocumentKind.INVOICE"/>
      <RecipientFields v-model="recipient" :members="members" :counterparties="counterparties"/>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.invoices.account')">
          <SelectInput v-model="accountValue" data-testid="finance-document-account">
            <option :value="null" disabled>{{ t('finance.bookings.pickAccount') }}</option>
            <option v-for="account in accountChoices" :key="account.id" :value="account.id">{{ account.name }}</option>
          </SelectInput>
        </LabelledField>
        <FundSelect v-model="fundId" :account-id="accountId" test-id="finance-document-fund"/>
        <LabelledField :label="t('finance.bookings.category')">
          <SelectInput v-model="categoryValue" data-testid="finance-document-category">
            <option :value="null" disabled>{{ t('finance.budgets.pickCategory') }}</option>
            <option v-for="choice in categoryChoices" :key="choice.id" :value="choice.id">{{ choice.label }}</option>
          </SelectInput>
        </LabelledField>
        <LabelledField :label="t('finance.bookings.amount')">
          <TextInput v-model="amount" inputmode="decimal" autocomplete="off" data-testid="finance-document-amount"/>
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
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'file-invoice-dollar']" :disabled="running || !ready" data-testid="finance-document-issue" @click="issue">
          {{ t('finance.documents.issue') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
