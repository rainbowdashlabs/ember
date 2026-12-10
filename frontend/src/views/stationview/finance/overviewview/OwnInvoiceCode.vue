/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import Spinner from '@/components/feedback/Spinner.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {ownInvoicePaymentCodePath} from '@/api/finance'
import {useAuthImage} from '@/composables/useAuthImage'

/**
 * The payment code for what is still open of one of the reader's invoices, read with the session once it is shown, for
 * a banking app to scan. Scanning pays nothing: the banking app only fills in the transfer.
 */
const props = defineProps<{
  documentId: number
  reference: string
}>()

const {t} = useI18n()
const {src, loading, failed} = useAuthImage(() => ownInvoicePaymentCodePath(props.documentId))
</script>

<template>
  <div class="flex flex-col items-center gap-2 py-2" :data-testid="`finance-own-invoice-code-${documentId}`">
    <Spinner v-if="loading" size="md"/>
    <p v-else-if="failed" class="text-sm text-error">{{ t('finance.ownInvoices.codeFailed') }}</p>
    <img v-else-if="src" :src="src" :alt="t('finance.ownInvoices.codeAlt', {reference})" class="h-48 w-48 rounded bg-white p-2"/>
    <MutedText tag="p" size="sm" class="text-center">{{ t('finance.paymentCode.scan') }}</MutedText>
  </div>
</template>
