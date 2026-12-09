/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {InvoiceDirection, type FinanceCategory, type FinanceReimbursement} from '@/api/generated/schema'
import {approveReimbursement} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import FundSelect from '@/components/finance/FundSelect.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {invoiceCategories} from '@/components/finance/invoices'
import {approvalCategoryOf} from '@/components/finance/reimbursementBudget'
import {formatCents} from '@/components/finance/money'
import {useDialogForm} from '@/composables/useDialogForm'
import MemberPayout from './MemberPayout.vue'

/**
 * Approves an assigned reimbursement on the account it is assigned to: the fund it is paid from, its own or another
 * fund of the account the reader keeps the books of, and what the money was for, a category of spending or of both
 * directions. Moving it to another account is left to whoever sorts reimbursements. Where it is paid to shows below.
 * Where the appointment it was spent for has a budget counting the assigned account and fund, its category comes
 * preset, and it goes again once another fund is chosen that the budget does not count.
 * The amount shown goes along, so an approval is refused when the member changed it meanwhile.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  reimbursement: FinanceReimbursement | null
  /** The name of the account and fund it is assigned to. */
  accountName: string
  categories: readonly FinanceCategory[]
  onApproved: () => Promise<void> | void
}>()

const {t} = useI18n()
const accountId = computed(() => props.reimbursement?.accountId ?? null)
const fundId = ref<number | null>(null)
const categoryId = ref<number | null>(null)
const categoryChoices = computed(() => invoiceCategories(props.categories, InvoiceDirection.INCOMING, null))

function idOf(value: string | number | null | undefined): number | null {
  return value === null || value === undefined || value === '' ? null : Number(value)
}

const categoryValue = computed({get: () => categoryId.value, set: value => { categoryId.value = idOf(value) }})
/** The category preset from the budget of the reimbursement's appointment, null where none was preset. */
const preset = ref<number | null>(null)

watch(fundId, chosen => {
  const reimbursement = props.reimbursement
  if (!reimbursement || preset.value === null || categoryId.value !== preset.value) return
  const offered = categoryChoices.value.map(choice => choice.id)
  if (approvalCategoryOf(reimbursement, chosen ?? reimbursement.fundId, offered) === null) {
    categoryId.value = null
    preset.value = null
  }
})

const {running, failure, run: approve} = useDialogForm(open, () => {
  const reimbursement = props.reimbursement
  fundId.value = null
  categoryId.value = reimbursement
    ? approvalCategoryOf(reimbursement, reimbursement.fundId, categoryChoices.value.map(choice => choice.id))
    : null
  preset.value = categoryId.value
}, async () => {
  if (!props.reimbursement || categoryId.value === null) return false
  await approveReimbursement(props.reimbursement.id, {
    categoryId: categoryId.value,
    amountCents: props.reimbursement.amountCents,
    fundId: fundId.value,
  })
}, () => props.onApproved())
</script>

<template>
  <FormDialog v-model="open" :ready="reimbursement !== null" :title="t('finance.reimbursements.approveTitle')"
              :submit-label="t('finance.reimbursements.approve')" :failure="failure" :running="running"
              :disabled="categoryId === null" submit-testid="finance-reimbursement-approve-submit" @submit="approve">
    <template v-if="reimbursement">
      <MutedText tag="p">{{ t('finance.reimbursements.summary', {member: reimbursement.memberName, description: reimbursement.description, amount: formatCents(reimbursement.amountCents)}) }}</MutedText>
      <MutedText tag="p" size="sm" data-testid="finance-reimbursement-approve-account">{{ t('finance.reimbursements.assignedOn', {place: accountName}) }}</MutedText>
      <div class="grid gap-4 sm:grid-cols-2">
        <FundSelect v-model="fundId" :account-id="accountId" kept-only test-id="finance-reimbursement-approve-fund"/>
        <LabelledField :label="t('finance.bookings.category')">
          <SelectInput v-model="categoryValue" data-testid="finance-reimbursement-approve-category">
            <option :value="null" disabled>{{ t('finance.budgets.pickCategory') }}</option>
            <option v-for="choice in categoryChoices" :key="choice.id" :value="choice.id">{{ choice.label }}</option>
          </SelectInput>
        </LabelledField>
      </div>
      <MemberPayout :reimbursement="reimbursement"/>
    </template>
  </FormDialog>
</template>
