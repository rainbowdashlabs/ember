/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import type {InvoiceView} from '@/api/generated/schema'
import {getInvoiceFile} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAuthImage} from '@/composables/useAuthImage'
import {saveBlob} from '@/util/saveBlob'

/**
 * The file of an invoice. A PDF or a picture shows right here, fetched with the reader's session and
 * shown from a local address that is given back when the page goes; any other file is offered for
 * saving. Saving is offered for every file.
 */
const props = defineProps<{
  view: InvoiceView
}>()

const {t} = useI18n()
const inline = computed(() => props.view.mimeType === 'application/pdf' || props.view.mimeType.startsWith('image/'))
const {src, loading, failed} = useAuthImage(() => inline.value ? `/finance/invoices/${props.view.invoice.id}/file` : null)

const {running: saving, failure, run: save} = useAsyncAction(async () => {
  await saveBlob(await getInvoiceFile(props.view.invoice.id), props.view.fileName)
})
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="finance-invoice-preview">
    <Spinner v-if="loading" size="md"/>
    <iframe v-else-if="src && view.mimeType === 'application/pdf'" :src="src" :title="view.title" class="h-[70vh] w-full rounded border-0"
            data-testid="finance-invoice-pdf"/>
    <img v-else-if="src" :src="src" :alt="view.title" class="max-h-[70vh] w-full object-contain" data-testid="finance-invoice-image"/>
    <MutedText v-else tag="p">{{ failed ? t('finance.invoices.previewFailed') : t('finance.invoices.noPreview') }}</MutedText>
    <div class="flex flex-wrap items-center justify-between gap-2">
      <MutedText tag="span" size="sm">{{ view.fileName }}</MutedText>
      <SecondaryButton :icon="['fas', 'download']" :disabled="saving" data-testid="finance-invoice-download" @click="save">
        {{ t('finance.invoices.download') }}
      </SecondaryButton>
    </div>
    <FailureAlert :failure="failure"/>
  </NeutralContainer>
</template>
