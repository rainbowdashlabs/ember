/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SuccessButton from '@/components/button/SuccessButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import {InvoiceAction} from '@/api/generated/schema'

/**
 * What the reader may do with an invoice, as the server allows it: saving the form, letting an invoice in the
 * inbox through once the form holds what it needs, paying it, cancelling or reopening it, and deleting it.
 */
const props = defineProps<{
  /** What the server allows the reader with the invoice. */
  actions: readonly InvoiceAction[]
  busy: boolean
  /** Whether the form can be saved as it is. */
  savable: boolean
  /** Whether the form holds what an invoice needs to leave the inbox. */
  approvable: boolean
}>()

function allows(action: InvoiceAction): boolean {
  return props.actions.includes(action)
}

const emit = defineEmits<{
  save: []
  approve: []
  cancel: [cancelled: boolean]
  remove: []
  pay: []
}>()

const {t} = useI18n()
</script>

<template>
  <ButtonRow>
    <PrimaryButton v-if="allows(InvoiceAction.EDIT)" :icon="['fas', 'floppy-disk']" :disabled="busy || !savable" data-testid="finance-invoice-save" @click="emit('save')">
      {{ t('common.save') }}
    </PrimaryButton>
    <SuccessButton v-if="allows(InvoiceAction.APPROVE)" :icon="['fas', 'check']" :disabled="busy || !approvable" data-testid="finance-invoice-approve"
                   @click="emit('approve')">
      {{ t('finance.invoices.approve') }}
    </SuccessButton>
    <SuccessButton v-if="allows(InvoiceAction.PAY)" :icon="['fas', 'money-bill-wave']" :disabled="busy" data-testid="finance-invoice-pay"
                   @click="emit('pay')">
      {{ t('finance.payment.pay') }}
    </SuccessButton>
    <SecondaryButton v-if="allows(InvoiceAction.CANCEL)" :icon="['fas', 'ban']" :disabled="busy" data-testid="finance-invoice-cancel" @click="emit('cancel', true)">
      {{ t('finance.invoices.cancel') }}
    </SecondaryButton>
    <SecondaryButton v-if="allows(InvoiceAction.REOPEN)" :icon="['fas', 'rotate-left']" :disabled="busy" data-testid="finance-invoice-reopen"
                     @click="emit('cancel', false)">
      {{ t('finance.invoices.reopen') }}
    </SecondaryButton>
    <ErrorButton v-if="allows(InvoiceAction.DELETE)" :icon="['fas', 'trash']" :disabled="busy" data-testid="finance-invoice-remove" @click="emit('remove')">
      {{ t('common.delete') }}
    </ErrorButton>
  </ButtonRow>
</template>
