/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceAccount, FinanceReimbursement} from '@/api/generated/schema'
import {submitReimbursement, updateReimbursement} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import FileUploadField from '@/components/input/FileUploadField.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {centsAsInput, parseEuro} from '@/components/finance/money'
import {INVOICE_MAX_BYTES} from '@/components/finance/uploads'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * Asks for money laid out for the station back, or changes a request still submitted: what it was for, the
 * amount, and the account it is paid from where the member knows. A new one carries its receipt as a file;
 * the receipt of one already filed stays.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** The reimbursement to change, or nothing for a new one. */
  reimbursement: FinanceReimbursement | null
  /** The accounts the member may suggest, which are the ones they read. */
  accounts: readonly FinanceAccount[]
  onSaved: () => Promise<void> | void
}>()

const {t} = useI18n()
const description = ref('')
const amount = ref('')
const accountId = ref<number | null>(null)
const file = ref<File | null>(null)

const cents = computed(() => parseEuro(amount.value))
const amountError = computed(() => amount.value.trim() !== '' && (cents.value === null || cents.value <= 0) ? t('finance.invoices.problem.amount') : '')
const complete = computed(() => description.value.trim() !== '' && cents.value !== null && cents.value > 0 && (props.reimbursement !== null || file.value !== null))
const choices = computed(() => props.accounts.filter(account => !account.archived || account.id === accountId.value))

const accountValue = computed({
  get: () => accountId.value,
  set: (value: string | number | null | undefined) => { accountId.value = value === null || value === undefined || value === '' ? null : Number(value) },
})

const {running: saving, failure, run: save, clearError} = useAsyncAction(async () => {
  if (!complete.value || cents.value === null) return
  const request = {description: description.value.trim(), amountCents: cents.value, accountId: accountId.value}
  if (props.reimbursement) await updateReimbursement(props.reimbursement.id, request)
  else if (file.value) await submitReimbursement({...request, file: file.value})
  open.value = false
  await props.onSaved()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  description.value = props.reimbursement?.description ?? ''
  amount.value = props.reimbursement ? centsAsInput(props.reimbursement.amountCents) : ''
  accountId.value = props.reimbursement?.suggestedAccountId ?? null
  file.value = null
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <SubHeader>{{ reimbursement ? t('finance.reimbursements.edit') : t('finance.reimbursements.create') }}</SubHeader>
      <LabelledField help-as-hint :label="t('finance.reimbursements.description')" :help="t('finance.reimbursements.descriptionHelp')">
        <TextInput v-model="description" maxlength="200" data-testid="finance-reimbursement-description"/>
      </LabelledField>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.bookings.amountInEuro')" :error="amountError">
          <TextInput v-model="amount" inputmode="decimal" autocomplete="off" data-testid="finance-reimbursement-amount"/>
        </LabelledField>
        <LabelledField v-if="choices.length > 0" :label="t('finance.reimbursements.account')" :help="t('finance.reimbursements.accountHelp')" hint>
          <SelectInput v-model="accountValue" data-testid="finance-reimbursement-account">
            <option :value="null">{{ t('finance.reimbursements.noAccount') }}</option>
            <option v-for="account in choices" :key="account.id" :value="account.id">{{ account.name }}</option>
          </SelectInput>
        </LabelledField>
      </div>
      <FileUploadField v-if="!reimbursement" :max-size="INVOICE_MAX_BYTES" accept="application/pdf,image/*" :label="t('finance.reimbursements.receipt')"
                       :hint="t('finance.reimbursements.receiptHint')" droppable data-testid="finance-reimbursement-file" @select="picked => file = picked"/>
      <MutedText v-else tag="p" size="sm">{{ t('finance.reimbursements.receiptKept') }}</MutedText>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="saving || !complete" :icon="['fas', 'paper-plane']" data-testid="finance-reimbursement-submit" @click="save">
          {{ reimbursement ? t('common.save') : t('finance.reimbursements.submit') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
