/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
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
import type {InvoiceView, ProcurementResponse} from '@/api/generated/schema'
import {procurement} from '@/api'
import MoneyInput from '@/components/finance/MoneyInput.vue'
import {INVOICE_MAX_BYTES} from '@/components/finance/uploads'
import {useAsyncAction} from '@/composables/useAsyncAction'
import ProcurementBudgetField from './ProcurementBudgetField.vue'
import ProcurementInvoiceLine from './ProcurementInvoiceLine.vue'
import {candidateLabel, loadInvoiceCandidates} from './invoiceCandidates'
import ProcurementReimbursementField from './ProcurementReimbursementField.vue'

/**
 * What an order costs: its price, the budget it is ordered against, and what paid for it. The price is the order's
 * own and is set by hand. Where the station keeps its finances, a budget the reader owns or reads can be chosen, an
 * incoming invoice the reader sees there can be named, which shares its amount out as the prices of every order
 * naming it, or the invoice is handed in from here, which puts it into the finance inbox for the people who check
 * invoices. Gear a member bought names their paid reimbursement instead of an invoice.
 */
const modelValue = defineModel<boolean>({required: true})

const props = defineProps<{
  entry: ProcurementResponse
  /** Whether the station keeps its finances, which is where invoices are named from and handed in to. */
  withFinances: boolean
}>()

const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()

const priceCents = ref<number | null>(null)
const priceInvalid = ref(false)
const pickedInvoice = ref('')
const candidates = ref<InvoiceView[]>([])

const priceValid = computed(() => !priceInvalid.value && (priceCents.value === null || priceCents.value >= 0))

async function loadCandidates() {
  candidates.value = await loadInvoiceCandidates()
}

function close() {
  modelValue.value = false
}

const {running, failure, run, clearError} = useAsyncAction(async (change: () => Promise<unknown>) => {
  await change()
  emit('changed')
  close()
})

const savePrice = () => run(() => procurement.setPrice(props.entry.id, priceCents.value))
const link = () => run(() => procurement.linkInvoice(props.entry.id, Number(pickedInvoice.value)))
const unlink = () => run(() => procurement.unlinkInvoice(props.entry.id))
const handIn = (file: File) => run(() => procurement.handInInvoice(props.entry.id, file))

watch(modelValue, open => {
  if (!open) return
  clearError()
  priceCents.value = props.entry.priceCents ?? null
  pickedInvoice.value = ''
  candidates.value = []
  if (props.withFinances) void loadCandidates().catch(() => { candidates.value = [] })
}, {immediate: true})
</script>

<template>
  <Modal v-model="modelValue">
    <div class="space-y-4" data-testid="procurement-invoice-modal">
      <SubHeader>{{ t('procurement.priceTitle') }}</SubHeader>
      <FailureAlert :failure="failure"/>

      <LabelledField :label="t('procurement.price')" :help="t('procurement.priceHint')">
        <div class="flex gap-2">
          <MoneyInput v-model="priceCents" v-model:invalid="priceInvalid" data-testid="procurement-price-input"/>
          <PrimaryButton :disabled="running || !priceValid" data-testid="procurement-price-save" @click="savePrice">
            {{ t('common.save') }}
          </PrimaryButton>
        </div>
      </LabelledField>

      <template v-if="withFinances">
        <ProcurementBudgetField :entry="entry" :running="running" @act="run"/>

        <div v-if="entry.invoice" class="flex items-center justify-between gap-2 flex-wrap">
          <ProcurementInvoiceLine :invoice="entry.invoice"/>
          <SecondaryButton :disabled="running" data-testid="procurement-invoice-unlink" @click="unlink">
            {{ t('procurement.invoiceUnlink') }}
          </SecondaryButton>
        </div>

        <LabelledField :label="t('procurement.invoicePick')" :help="t('procurement.invoicePickHint')">
          <MutedText v-if="candidates.length === 0" data-testid="procurement-invoice-none">{{ t('procurement.invoiceNone') }}</MutedText>
          <div v-else class="flex gap-2">
            <SelectInput v-model="pickedInvoice" data-testid="procurement-invoice-pick">
              <option value="">{{ t('procurement.invoiceChoose') }}</option>
              <option v-for="view in candidates" :key="view.invoice.id" :value="String(view.invoice.id)">{{ candidateLabel(view) }}</option>
            </SelectInput>
            <PrimaryButton :disabled="running || !pickedInvoice" data-testid="procurement-invoice-link" @click="link">
              {{ t('procurement.invoiceLinkAction') }}
            </PrimaryButton>
          </div>
        </LabelledField>

        <FileUploadField :max-size="INVOICE_MAX_BYTES" accept="application/pdf,image/*,.xml,application/xml,text/xml"
                         :label="t('procurement.invoiceHandIn')" :hint="t('procurement.invoiceHandInHint')"
                         :disabled="running" data-testid="procurement-invoice-hand-in" @select="handIn"/>

        <ProcurementReimbursementField :entry="entry" :running="running" @act="run"/>
      </template>

      <ButtonRow align="end">
        <SecondaryButton @click="close">{{ t('common.close') }}</SecondaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
