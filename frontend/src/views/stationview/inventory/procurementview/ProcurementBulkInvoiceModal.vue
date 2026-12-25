/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import FileUploadField from '@/components/input/FileUploadField.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {InvoiceView} from '@/api/generated/schema'
import {procurement} from '@/api'
import {INVOICE_MAX_BYTES} from '@/components/finance/uploads'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {candidateLabel, loadInvoiceCandidates} from './invoiceCandidates'

/**
 * One invoice for several chosen orders, such as the pieces of one order for storage. An incoming invoice the reader
 * sees in the finances is named for all of them, or the invoice is handed in once into the finance inbox. Its amount
 * is shared out as the prices of every order naming it, keeping prices set by hand.
 */
const modelValue = defineModel<boolean>({required: true})

const props = defineProps<{
  procurementIds: number[]
}>()

const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()

const pickedInvoice = ref('')
const candidates = ref<InvoiceView[]>([])

function close() {
  modelValue.value = false
}

const {running, failure, run, clearError} = useAsyncAction(async (change: () => Promise<unknown>) => {
  await change()
  emit('changed')
  close()
})

const link = () => run(() => procurement.linkInvoiceToAll(props.procurementIds, Number(pickedInvoice.value)))
const handIn = (file: File) => run(() => procurement.handInInvoiceForAll(props.procurementIds, file))

watch(modelValue, open => {
  if (!open) return
  clearError()
  pickedInvoice.value = ''
  candidates.value = []
  void loadInvoiceCandidates().then(found => { candidates.value = found }).catch(() => { candidates.value = [] })
}, {immediate: true})
</script>

<template>
  <Modal v-model="modelValue">
    <div class="space-y-4" data-testid="procurement-bulk-invoice-modal">
      <SubHeader>{{ t('procurement.bulkInvoiceTitle', {n: procurementIds.length}) }}</SubHeader>
      <MutedText tag="p" size="sm">{{ t('procurement.bulkInvoiceHint') }}</MutedText>
      <FailureAlert :failure="failure"/>

      <LabelledField :label="t('procurement.invoicePick')" :help="t('procurement.invoicePickHint')">
        <MutedText v-if="candidates.length === 0" data-testid="procurement-bulk-invoice-none">{{ t('procurement.invoiceNone') }}</MutedText>
        <div v-else class="flex gap-2">
          <SelectInput v-model="pickedInvoice" data-testid="procurement-bulk-invoice-pick">
            <option value="">{{ t('procurement.invoiceChoose') }}</option>
            <option v-for="view in candidates" :key="view.invoice.id" :value="String(view.invoice.id)">{{ candidateLabel(view) }}</option>
          </SelectInput>
          <PrimaryButton :disabled="running || !pickedInvoice" data-testid="procurement-bulk-invoice-link" @click="link">
            {{ t('procurement.invoiceLinkAction') }}
          </PrimaryButton>
        </div>
      </LabelledField>

      <FileUploadField :max-size="INVOICE_MAX_BYTES" accept="application/pdf,image/*,.xml,application/xml,text/xml"
                       :label="t('procurement.invoiceHandIn')" :hint="t('procurement.invoiceHandInHint')"
                       :disabled="running" data-testid="procurement-bulk-invoice-hand-in" @select="handIn"/>

      <ButtonRow align="end">
        <SecondaryButton @click="close">{{ t('common.close') }}</SecondaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
