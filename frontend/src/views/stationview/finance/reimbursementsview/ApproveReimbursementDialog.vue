/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {InvoiceDirection, type FinanceAccount, type FinanceCategory, type FinanceReimbursement} from '@/api/generated/schema'
import {approveReimbursement} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import FundSelect from '@/components/finance/FundSelect.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {invoiceCategories} from '@/components/finance/invoices'
import {formatCents} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'
import MemberPayout from './MemberPayout.vue'

/**
 * Approves a reimbursement: the account it is paid from, among the ones the reader keeps the books of, and
 * what the money was for, a category of spending or of both directions. Where it is paid to shows below. The
 * amount shown goes along, so an approval is refused when the member changed it meanwhile.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  reimbursement: FinanceReimbursement | null
  /** The accounts the reader keeps the books of. */
  accounts: readonly FinanceAccount[]
  categories: readonly FinanceCategory[]
  onApproved: () => Promise<void> | void
}>()

const {t} = useI18n()
const accountId = ref<number | null>(null)
const fundId = ref<number | null>(null)
const categoryId = ref<number | null>(null)
const choices = computed(() => props.accounts.filter(account => !account.archived))
const categoryChoices = computed(() => invoiceCategories(props.categories, InvoiceDirection.INCOMING, null))

function idOf(value: string | number | null | undefined): number | null {
  return value === null || value === undefined || value === '' ? null : Number(value)
}

const accountValue = computed({get: () => accountId.value, set: value => { accountId.value = idOf(value) }})
const categoryValue = computed({get: () => categoryId.value, set: value => { categoryId.value = idOf(value) }})

const {running, failure, run: approve, clearError} = useAsyncAction(async () => {
  if (!props.reimbursement || accountId.value === null || categoryId.value === null) return
  await approveReimbursement(props.reimbursement.id, {
    accountId: accountId.value,
    categoryId: categoryId.value,
    amountCents: props.reimbursement.amountCents,
    fundId: fundId.value,
  })
  open.value = false
  await props.onApproved()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  const suggested = props.reimbursement?.accountId ?? null
  accountId.value = choices.value.some(account => account.id === suggested) ? suggested : null
  categoryId.value = null
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div v-if="reimbursement" class="space-y-4">
      <SubHeader>{{ t('finance.reimbursements.approveTitle') }}</SubHeader>
      <MutedText tag="p">{{ t('finance.reimbursements.summary', {member: reimbursement.memberName, description: reimbursement.description, amount: formatCents(reimbursement.amountCents)}) }}</MutedText>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.invoices.account')">
          <SelectInput v-model="accountValue" data-testid="finance-reimbursement-approve-account">
            <option :value="null" disabled>{{ t('finance.bookings.pickAccount') }}</option>
            <option v-for="account in choices" :key="account.id" :value="account.id">{{ account.name }}</option>
          </SelectInput>
        </LabelledField>
        <FundSelect v-model="fundId" :account-id="accountId" test-id="finance-reimbursement-approve-fund"/>
        <LabelledField :label="t('finance.bookings.category')">
          <SelectInput v-model="categoryValue" data-testid="finance-reimbursement-approve-category">
            <option :value="null" disabled>{{ t('finance.budgets.pickCategory') }}</option>
            <option v-for="choice in categoryChoices" :key="choice.id" :value="choice.id">{{ choice.label }}</option>
          </SelectInput>
        </LabelledField>
      </div>
      <MemberPayout :reimbursement="reimbursement"/>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'check']" :disabled="running || accountId === null || categoryId === null" data-testid="finance-reimbursement-approve-submit"
                       @click="approve">
          {{ t('finance.reimbursements.approve') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
