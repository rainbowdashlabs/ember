/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import IconButton from '@/components/button/IconButton.vue'
import MoneyInput from '@/components/finance/MoneyInput.vue'
import {VAT_RATES, type PositionDraft} from './invoicePositions'

/**
 * One position of an invoice being written: its text, quantity, unit and net unit price, its VAT rate where the holder
 * is liable to VAT, and the button that takes it out again. The last position stays.
 */
const position = defineModel<PositionDraft>({required: true})

defineProps<{
  /** Whether the holder is liable to VAT, so the position takes a rate. */
  vatLiable: boolean
  /** Whether the position may be taken out, which the only one may not. */
  removable: boolean
}>()

const emit = defineEmits<{
  remove: []
}>()

const {t} = useI18n()

const rate = computed({
  get: () => position.value.vatRate,
  set: (value: string | number | null | undefined) => { position.value.vatRate = VAT_RATES.find(candidate => candidate === Number(value)) ?? 0 },
})
</script>

<template>
  <div class="grid w-full grid-cols-2 gap-2 sm:grid-cols-[minmax(0,3fr)_minmax(0,1fr)_minmax(0,1fr)_minmax(0,1.5fr)_auto_auto]" data-testid="invoice-position-row">
    <TextInput v-model="position.text" class="col-span-2 sm:col-span-1" maxlength="200" :aria-label="t('finance.positions.text')"
               :placeholder="t('finance.positions.text')" data-testid="invoice-position-text"/>
    <TextInput v-model="position.quantity" inputmode="decimal" :aria-label="t('finance.positions.quantity')"
               :placeholder="t('finance.positions.quantity')" data-testid="invoice-position-quantity"/>
    <TextInput v-model="position.unit" maxlength="30" :aria-label="t('finance.positions.unit')"
               :placeholder="t('finance.positions.unit')" data-testid="invoice-position-unit"/>
    <MoneyInput v-model="position.unitPriceCents" :aria-label="t('finance.positions.unitPrice')"
                :placeholder="t('finance.positions.unitPrice')" data-testid="invoice-position-price"/>
    <SelectInput v-if="vatLiable" v-model="rate" :aria-label="t('finance.positions.vatRate')" data-testid="invoice-position-rate">
      <option v-for="option in VAT_RATES" :key="option" :value="option">{{ t('finance.positions.rateOption', {rate: option}) }}</option>
    </SelectInput>
    <IconButton :icon="['fas', 'trash']" :label="t('finance.positions.remove')" :disabled="!removable"
                data-testid="invoice-position-remove" @click="emit('remove')"/>
  </div>
</template>
