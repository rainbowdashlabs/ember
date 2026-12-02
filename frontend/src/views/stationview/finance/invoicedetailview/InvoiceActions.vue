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
import {InvoiceStatus} from '@/api/generated/schema'

/**
 * What can be done with an invoice the reader handles: saving the form, letting an invoice in the inbox
 * through once it has an account, an amount and a category, paying an open one, cancelling an open
 * one or reopening a cancelled one, and deleting it.
 */
defineProps<{
  status: InvoiceStatus
  busy: boolean
  /** Whether the form can be saved as it is. */
  savable: boolean
  /** Whether the form holds what an invoice needs to leave the inbox, on an account the reader keeps the books of. */
  approvable: boolean
  /** Whether the reader may pay the invoice: it is open and the reader keeps the books of its account. */
  payable?: boolean
}>()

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
    <PrimaryButton :icon="['fas', 'floppy-disk']" :disabled="busy || !savable" data-testid="finance-invoice-save" @click="emit('save')">
      {{ t('common.save') }}
    </PrimaryButton>
    <SuccessButton v-if="status === InvoiceStatus.INBOX" :icon="['fas', 'check']" :disabled="busy || !approvable" data-testid="finance-invoice-approve"
                   @click="emit('approve')">
      {{ t('finance.invoices.approve') }}
    </SuccessButton>
    <SuccessButton v-if="status === InvoiceStatus.OPEN && payable" :icon="['fas', 'money-bill-wave']" :disabled="busy" data-testid="finance-invoice-pay"
                   @click="emit('pay')">
      {{ t('finance.payment.pay') }}
    </SuccessButton>
    <SecondaryButton v-if="status === InvoiceStatus.OPEN" :icon="['fas', 'ban']" :disabled="busy" data-testid="finance-invoice-cancel" @click="emit('cancel', true)">
      {{ t('finance.invoices.cancel') }}
    </SecondaryButton>
    <SecondaryButton v-if="status === InvoiceStatus.CANCELLED" :icon="['fas', 'rotate-left']" :disabled="busy" data-testid="finance-invoice-reopen"
                     @click="emit('cancel', false)">
      {{ t('finance.invoices.reopen') }}
    </SecondaryButton>
    <ErrorButton :icon="['fas', 'trash']" :disabled="busy" data-testid="finance-invoice-remove" @click="emit('remove')">
      {{ t('common.delete') }}
    </ErrorButton>
  </ButtonRow>
</template>
