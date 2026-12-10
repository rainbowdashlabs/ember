/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {BorrowerInvoice} from '@/api/generated/schema'
import {useAuthImage} from '@/composables/useAuthImage'
import {downloadAuthed} from '@/util/downloadAuthed'
import {formatCents} from '@/util/price'

/**
 * The invoice of a loan as its borrower sees it, a guest on the page of their link or a member on their own loan:
 * its number, what it asks for and what is still open, the PDF to download, and a payment code for a banking app
 * while something is open. Nothing shows before the station issues an invoice.
 *
 * <p>Where the invoice is read from is the caller's. The payment code is a picture at an address: a public one loads
 * as it is, one behind the reader's session is fetched with it first.
 */
const props = defineProps<{
  /** Reads the invoice, or null while none is issued. */
  load: () => Promise<BorrowerInvoice | null>
  /** Where the PDF is read, relative to the API. */
  fileUrl: string
  /** Where the payment code is read: a full address for a public picture, relative to the API where authed. */
  codeUrl: string
  /** Whether the payment code needs the reader's session, so it is fetched rather than linked. */
  codeAuthed?: boolean
}>()

const {t} = useI18n()
const invoice = ref<BorrowerInvoice | null>(null)
const codeBroken = ref(false)
const downloadFailed = ref(false)

const payable = computed(() => invoice.value?.payable ?? false)
const authedCode = useAuthImage(() => (props.codeAuthed && payable.value ? props.codeUrl : null))
const codeSource = computed(() => (props.codeAuthed ? authedCode.src.value : props.codeUrl))
const codeShown = computed(() => payable.value && !codeBroken.value && !authedCode.failed.value && !!codeSource.value)

onMounted(async () => {
  invoice.value = await props.load().catch(() => null)
})

async function download() {
  if (!invoice.value) return
  downloadFailed.value = false
  try {
    await downloadAuthed(props.fileUrl, `${invoice.value.reference}.pdf`)
  } catch {
    downloadFailed.value = true
  }
}
</script>

<template>
  <div>
    <NeutralContainer v-if="invoice" class="space-y-3" data-testid="borrower-invoice">
      <SubHeader>{{ t('borrowerInvoice.title') }}</SubHeader>
      <p>{{ t('borrowerInvoice.amount', {reference: invoice.reference, amount: formatCents(invoice.amountCents)}) }}</p>
      <p v-if="invoice.state === 'SETTLED'" class="font-medium" data-testid="borrower-invoice-paid">{{ t('borrowerInvoice.paid') }}</p>
      <p v-else-if="invoice.payable" class="font-medium" data-testid="borrower-invoice-open">
        {{ t('borrowerInvoice.open', {open: formatCents(invoice.openCents)}) }}
      </p>
      <div v-if="codeShown" class="space-y-1">
        <img :src="codeSource ?? undefined" :alt="t('borrowerInvoice.codeAlt')" class="size-48"
             data-testid="borrower-invoice-code" @error="codeBroken = true"/>
        <MutedText tag="p">{{ t('borrowerInvoice.codeHint') }}</MutedText>
      </div>
      <MutedText v-if="downloadFailed" tag="p" data-testid="borrower-invoice-download-failed">{{ t('borrowerInvoice.downloadFailed') }}</MutedText>
      <ButtonRow align="end">
        <SecondaryButton :icon="['fas', 'download']" data-testid="borrower-invoice-file" @click="download">
          {{ t('borrowerInvoice.download') }}
        </SecondaryButton>
      </ButtonRow>
    </NeutralContainer>
  </div>
</template>
