/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import * as manage from '@/api/publicRentalManage'
import type {BorrowerInvoice} from '@/api/generated/schema'
import {downloadAuthed} from '@/util/downloadAuthed'
import {formatCents} from '@/util/price'

/**
 * The invoice of the guest's loan on the page of their link: its number, what it asks for and what is still open, the
 * PDF to download, and a payment code for a banking app while something is open. Nothing shows before the station
 * issues an invoice.
 */
const props = defineProps<{
  token: string
}>()

const {t} = useI18n()
const invoice = ref<BorrowerInvoice | null>(null)
const codeUrl = manage.guestRentalPaymentCodeUrl(props.token)
const codeShown = ref(true)
const downloadFailed = ref(false)

onMounted(async () => {
  invoice.value = await manage.getGuestRentalInvoice(props.token).catch(() => null)
})

async function download() {
  if (!invoice.value) return
  downloadFailed.value = false
  try {
    await downloadAuthed(manage.guestRentalInvoiceFileUrl(props.token), `${invoice.value.reference}.pdf`)
  } catch {
    downloadFailed.value = true
  }
}
</script>

<template>
  <div>
  <NeutralContainer v-if="invoice" class="space-y-3" data-testid="rental-manage-invoice">
    <SubHeader>{{ t('publicRentalManage.invoiceTitle') }}</SubHeader>
    <p>{{ t('publicRentalManage.invoiceAmount', {reference: invoice.reference, amount: formatCents(invoice.amountCents)}) }}</p>
    <p v-if="invoice.state === 'SETTLED'" class="font-medium" data-testid="rental-manage-invoice-paid">{{ t('publicRentalManage.invoicePaid') }}</p>
    <p v-else-if="invoice.payable" class="font-medium" data-testid="rental-manage-invoice-open">
      {{ t('publicRentalManage.invoiceOpen', {open: formatCents(invoice.openCents)}) }}
    </p>
    <div v-if="invoice.payable && codeShown" class="space-y-1">
      <img :src="codeUrl" :alt="t('publicRentalManage.invoiceCodeAlt')" class="size-48"
           data-testid="rental-manage-invoice-code" @error="codeShown = false">
      <MutedText tag="p">{{ t('publicRentalManage.invoiceCodeHint') }}</MutedText>
    </div>
    <MutedText v-if="downloadFailed" tag="p" data-testid="rental-manage-invoice-download-failed">{{ t('publicRentalManage.invoiceDownloadFailed') }}</MutedText>
    <ButtonRow align="end">
      <SecondaryButton :icon="['fas', 'download']" data-testid="rental-manage-invoice-file" @click="download">
        {{ t('publicRentalManage.invoiceDownload') }}
      </SecondaryButton>
    </ButtonRow>
  </NeutralContainer>
  </div>
</template>
