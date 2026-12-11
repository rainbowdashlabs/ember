/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import {ReadingSource, type InvoiceView} from '@/api/generated/schema'
import EInvoiceDocument from './EInvoiceDocument.vue'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAuthImage} from '@/composables/useAuthImage'
import {saveBlob} from '@/util/saveBlob'

/**
 * The file of an invoice. A PDF or a picture shows right here, fetched with the reader's session and shown from a
 * local address that is given back when the page goes. An e-invoice that arrived as XML is drawn from what was read
 * of it; any other file is offered for saving. Saving is offered for every file. A paid invoice with a stamped copy
 * shows that copy, and the file as it arrived one switch away.
 */
const props = withDefaults(defineProps<{
  view: InvoiceView
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
}>(), {source: () => localFinanceSource()})

const {t} = useI18n()
const original = ref(false)
const stamped = computed(() => props.view.invoice.paidCopy && !original.value)
const inline = computed(() => stamped.value || props.view.mimeType === 'application/pdf' || props.view.mimeType.startsWith('image/'))
const pdf = computed(() => stamped.value || props.view.mimeType === 'application/pdf')
const {src, loading, failed} = useAuthImage(() => inline.value ? props.source.invoiceFilePath(props.view.invoice.id, original.value) : null)
/** Why nothing is shown: the picture failed, the file is an e-invoice's XML, or a kind no browser shows. */
const noPreviewText = computed(() => {
  if (failed.value) return t('finance.invoices.previewFailed')
  return props.view.mimeType.endsWith('xml') ? t('finance.invoices.xmlPreview') : t('finance.invoices.noPreview')
})

const drawsEInvoice = computed(() => !inline.value && props.view.reading?.source === ReadingSource.E_INVOICE)

const {running: saving, failure, run: save} = useAsyncAction(async () => {
  await saveBlob(await props.source.invoiceFile(props.view.invoice.id, original.value), props.view.fileName)
})
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="finance-invoice-preview">
    <Spinner v-if="loading" size="md"/>
    <iframe v-else-if="src && pdf" :src="src" :title="view.title" class="h-[70vh] w-full rounded border-0"
            data-testid="finance-invoice-pdf"/>
    <img v-else-if="src" :src="src" :alt="view.title" class="max-h-[70vh] w-full object-contain" data-testid="finance-invoice-image"/>
    <EInvoiceDocument v-else-if="drawsEInvoice && view.reading" :reading="view.reading" :direction="view.invoice.direction"/>
    <MutedText v-else tag="p" data-testid="finance-invoice-no-preview">{{ noPreviewText }}</MutedText>
    <div class="flex flex-wrap items-center justify-between gap-2">
      <MutedText tag="span" size="sm">{{ stamped ? t('finance.payment.stampedCopy') : view.fileName }}</MutedText>
      <ToggleSetting v-if="view.invoice.paidCopy" v-model="original" :label="t('finance.payment.showOriginal')" data-testid="finance-invoice-original"/>
      <SecondaryButton :icon="['fas', 'download']" :disabled="saving" data-testid="finance-invoice-download" @click="save">
        {{ t('finance.invoices.download') }}
      </SecondaryButton>
    </div>
    <FailureAlert :failure="failure"/>
  </NeutralContainer>
</template>
