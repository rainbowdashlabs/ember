/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import FileUploadField from '@/components/input/FileUploadField.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {InvoiceDirection, type InvoiceView} from '@/api/generated/schema'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * Puts invoices into the inbox, picked or dropped, as invoices received or sent. Every file becomes an
 * invoice of its own, which is then read in and checked from the inbox. On an account a partner station shares
 * the invoices go to that station, onto the account.
 */
const props = withDefaults(defineProps<{
  onUploaded: (uploaded: InvoiceView[]) => Promise<void> | void
  /** Where the invoices go, the station's own inbox where left out. */
  source?: FinanceSource
}>(), {source: () => localFinanceSource()})

/** Whether the files are invoices received or sent; a screen may set it, as when it leads here for one sent. */
const direction = defineModel<InvoiceDirection>('direction', {default: InvoiceDirection.INCOMING})

const {t} = useI18n()
const DIRECTIONS = [InvoiceDirection.INCOMING, InvoiceDirection.OUTGOING]

const directionValue = computed({
  get: () => direction.value,
  set: (value: string | number | null | undefined) => { direction.value = DIRECTIONS.find(option => option === value) ?? InvoiceDirection.INCOMING },
})

const {running, failure, run: upload} = useAsyncAction(async (files: File[]) => {
  const uploaded: InvoiceView[] = []
  for (const file of files) uploaded.push(await props.source.uploadInvoice(file, direction.value))
  await props.onUploaded(uploaded)
})
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="finance-invoice-upload">
    <SubHeader>{{ t('finance.invoices.uploadTitle') }}</SubHeader>
    <LabelledField :label="t('finance.invoices.direction')">
      <SelectInput v-model="directionValue" data-testid="finance-invoice-upload-direction">
        <option v-for="option in DIRECTIONS" :key="option" :value="option">{{ t(`finance.invoices.directionName.${option}`) }}</option>
      </SelectInput>
    </LabelledField>
    <FileUploadField :max-size="source.maxInvoiceBytes" accept="application/pdf,image/*,.xml,application/xml,text/xml" :label="t('finance.invoices.uploadPick')"
                     :hint="t('finance.invoices.uploadHint')" :disabled="running" multiple droppable
                     @select="file => upload([file])" @select-many="files => upload(files)"/>
    <FailureAlert :failure="failure"/>
  </NeutralContainer>
</template>
