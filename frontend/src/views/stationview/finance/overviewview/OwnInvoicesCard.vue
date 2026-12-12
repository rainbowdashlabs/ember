/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import HintIcon from '@/components/typography/HintIcon.vue'
import MutedText from '@/components/typography/MutedText.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import IconButton from '@/components/button/IconButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ClaimStateBadge from '@/components/finance/ClaimStateBadge.vue'
import {formatCents} from '@/components/finance/money'
import {ClaimState, type FinanceOwnIssuedInvoice} from '@/api/generated/schema'
import {listOwnInvoices, ownDocumentFilePath} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {downloadAuthed} from '@/util/downloadAuthed'
import {formatDate} from '@/util/format'
import OwnInvoiceCode from './OwnInvoiceCode.vue'

/**
 * The invoices the organisation issued to the reader and to the members in their care, such as one for a loan, open
 * first: each with its number, purpose, amount and what is still open, a badge for where it stands, when it is due,
 * and the member's name where it is for somebody in their care. Every invoice offers its PDF; while something is open,
 * the payment code for it shows on request. Dues and their invoices stay on the dues card. The card is left out while
 * nobody of them was issued an invoice.
 */
const {t} = useI18n()
const invoices = ref<FinanceOwnIssuedInvoice[]>([])
const shownCode = ref<number | null>(null)

const {failure} = useAsyncLoader(async () => {
  invoices.value = await listOwnInvoices()
})

const download = useAsyncAction(async (invoice: FinanceOwnIssuedInvoice) => {
  await downloadAuthed(ownDocumentFilePath(invoice.documentId), `${invoice.reference}.pdf`)
})

function partlyPaid(invoice: FinanceOwnIssuedInvoice): boolean {
  return invoice.state === ClaimState.OPEN && invoice.openCents > 0 && invoice.openCents < invoice.amountCents
}

function toggleCode(invoice: FinanceOwnIssuedInvoice) {
  shownCode.value = shownCode.value === invoice.documentId ? null : invoice.documentId
}
</script>

<template>
  <FailureAlert v-if="failure" :failure="failure"/>
  <NeutralContainer v-else-if="invoices.length > 0" class="space-y-3" data-testid="finance-own-invoices">
    <div class="flex items-center gap-1">
      <SubHeader>{{ t('finance.ownInvoices.title') }}</SubHeader>
      <HintIcon :text="t('finance.ownInvoices.hint')"/>
    </div>
    <FailureAlert :failure="download.failure.value"/>
    <ul class="divide-y divide-(--border)">
      <li v-for="invoice in invoices" :key="invoice.documentId" class="space-y-1 py-2" :data-testid="`finance-own-invoice-${invoice.documentId}`">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <div class="flex min-w-0 flex-wrap items-center gap-2">
            <span class="font-medium">{{ invoice.reference }}</span>
            <InfoBadge v-if="invoice.ward" :data-testid="`finance-own-invoice-ward-${invoice.documentId}`">{{ invoice.recipient }}</InfoBadge>
            <InfoBadge v-if="partlyPaid(invoice)" :data-testid="`finance-own-invoice-state-${invoice.documentId}`" data-state="PARTLY_PAID">
              {{ t('finance.ownInvoices.partlyPaid') }}
            </InfoBadge>
            <ClaimStateBadge v-else :state="invoice.state" :data-testid="`finance-own-invoice-state-${invoice.documentId}`" :data-state="invoice.state"/>
          </div>
          <div class="flex items-center gap-2">
            <span class="font-mono">{{ formatCents(invoice.amountCents) }}</span>
            <IconButton :icon="['fas', 'file-pdf']" :label="t('finance.ownInvoices.download', {reference: invoice.reference})"
                        :data-testid="`finance-own-invoice-download-${invoice.documentId}`" @click="download.run(invoice)"/>
            <SecondaryButton v-if="invoice.payable" :icon="['fas', 'qrcode']" :aria-expanded="shownCode === invoice.documentId"
                             :data-testid="`finance-own-invoice-pay-${invoice.documentId}`" @click="toggleCode(invoice)">
              {{ shownCode === invoice.documentId ? t('finance.ownInvoices.hideCode') : t('finance.ownInvoices.showCode') }}
            </SecondaryButton>
          </div>
        </div>
        <MutedText tag="p" size="sm">
          {{ invoice.purpose }}
          <template v-if="invoice.dueOn"> · {{ t('finance.ownInvoices.dueOn', {date: formatDate(invoice.dueOn)}) }}</template>
          <template v-else> · {{ t('finance.ownInvoices.issuedOn', {date: formatDate(invoice.issuedOn)}) }}</template>
          <template v-if="invoice.state === ClaimState.OPEN && invoice.openCents > 0"> · {{ t('finance.ownInvoices.open', {open: formatCents(invoice.openCents)}) }}</template>
        </MutedText>
        <OwnInvoiceCode v-if="invoice.payable && shownCode === invoice.documentId" :document-id="invoice.documentId" :reference="invoice.reference"/>
      </li>
    </ul>
  </NeutralContainer>
</template>
