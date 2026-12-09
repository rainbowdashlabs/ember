/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceReimbursement, ReimbursementTarget} from '@/api/generated/schema'
import {assignReimbursement} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {formatCents} from '@/components/finance/money'
import {useDialogForm} from '@/composables/useDialogForm'

/**
 * Assigns a reimbursement to an account of the organisation and one of its funds, or to another one while it is not
 * approved. Its bookkeepers are notified and approve and pay it from there. A fund is offered only on an account
 * with more than one.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  reimbursement: FinanceReimbursement | null
  /** The accounts and funds reimbursements may be assigned to. */
  targets: readonly ReimbursementTarget[]
  onAssigned: () => Promise<void> | void
}>()

const {t} = useI18n()
const accountId = ref<number | null>(null)
const fundId = ref<number | null>(null)
const funds = computed(() => props.targets.find(entry => entry.accountId === accountId.value)?.funds ?? [])

function idOf(value: string | number | null | undefined): number | null {
  return value === null || value === undefined || value === '' ? null : Number(value)
}

const accountValue = computed({
  get: () => accountId.value,
  set: value => {
    accountId.value = idOf(value)
    fundId.value = funds.value[0]?.id ?? null
  },
})
const fundValue = computed({get: () => fundId.value, set: value => { fundId.value = idOf(value) }})

const {running, failure, run: assign} = useDialogForm(open, () => {
  const current = props.reimbursement
  const known = props.targets.some(entry => entry.accountId === current?.accountId)
  accountId.value = known ? current?.accountId ?? null : null
  fundId.value = known ? current?.fundId ?? funds.value[0]?.id ?? null : null
}, async () => {
  if (!props.reimbursement || accountId.value === null) return false
  await assignReimbursement(props.reimbursement.id, {accountId: accountId.value, fundId: fundId.value})
}, () => props.onAssigned())
</script>

<template>
  <FormDialog v-model="open" :ready="reimbursement !== null" :title="t('finance.reimbursements.assignTitle')"
              :submit-label="t('finance.reimbursements.assign')" :submit-icon="['fas', 'arrow-right']" :failure="failure" :running="running"
              :disabled="accountId === null" submit-testid="finance-reimbursement-assign-submit" @submit="assign">
    <template v-if="reimbursement">
      <MutedText tag="p">{{ t('finance.reimbursements.summary', {member: reimbursement.memberName, description: reimbursement.description, amount: formatCents(reimbursement.amountCents)}) }}</MutedText>
      <MutedText tag="p" size="sm">{{ t('finance.reimbursements.assignHint') }}</MutedText>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.invoices.account')">
          <SelectInput v-model="accountValue" data-testid="finance-reimbursement-assign-account">
            <option :value="null" disabled>{{ t('finance.bookings.pickAccount') }}</option>
            <option v-for="entry in targets" :key="entry.accountId" :value="entry.accountId">{{ entry.accountName }}</option>
          </SelectInput>
        </LabelledField>
        <LabelledField v-if="funds.length > 1" :label="t('finance.funds.fund')">
          <SelectInput v-model="fundValue" data-testid="finance-reimbursement-assign-fund">
            <option v-for="fund in funds" :key="fund.id" :value="fund.id">{{ fund.name }}</option>
          </SelectInput>
        </LabelledField>
      </div>
    </template>
  </FormDialog>
</template>
