/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import Alert from '@/components/feedback/Alert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {FinanceInvoiceHolder} from '@/api/generated/schema'

/**
 * Where an invoice's holder is not liable to VAT: a line that the invoice charges none and prints the holder's VAT note
 * instead, or, while that note is not entered, an alert that the invoice cannot be issued until it is.
 */
defineProps<{
  holder: FinanceInvoiceHolder | null
}>()

const {t} = useI18n()
</script>

<template>
  <template v-if="holder && !holder.vatLiable">
    <MutedText v-if="holder.vatNote" tag="p" size="sm" data-testid="invoice-not-liable">
      {{ t('finance.positions.notLiable', {holder: holder.name}) }}
    </MutedText>
    <Alert v-else variant="error" data-testid="invoice-vat-note-missing">{{ t('finance.positions.noteMissing', {holder: holder.name}) }}</Alert>
  </template>
</template>
