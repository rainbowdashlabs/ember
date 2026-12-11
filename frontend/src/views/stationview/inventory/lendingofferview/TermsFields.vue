/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import DecimalInput from '@/components/input/number/DecimalInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import type {PriceUnit} from '@/api/generated/schema'
import {PRICE_UNITS} from '@/components/lending/linePrice'
import type {TermsDraft} from './termsDraft'

/**
 * The fields of a row's terms: a price per day, weekend, week and loan, any of them empty, and unless only the prices
 * are asked for, a note, the maximum per request and the longest a loan may last.
 */
const draft = defineModel<TermsDraft>({required: true})
defineProps<{
  /** Whether only the prices are asked for, as when several rows get one price. */
  onlyPrice?: boolean
  disabled?: boolean
}>()

const {t} = useI18n()
const fieldId = useId()
const noteId = useId()
const maxId = useId()
const longestId = useId()

const maxPerRequest = computed(() => draft.value.maxPerRequest as number | undefined)
const longestDays = computed(() => draft.value.longestDays as number | undefined)

function eurosIn(unit: PriceUnit): number | undefined {
  return draft.value.euros[unit] as number | undefined
}

function setPrice(unit: PriceUnit, value: number | undefined) {
  draft.value = {...draft.value, euros: {...draft.value.euros, [unit]: value}}
}

function set<K extends keyof TermsDraft>(key: K, value: TermsDraft[K]) {
  draft.value = {...draft.value, [key]: value}
}
</script>

<template>
  <div class="space-y-3" data-testid="lending-terms-fields">
    <div class="grid grid-cols-2 gap-3 sm:grid-cols-4">
      <div v-for="unit in PRICE_UNITS" :key="unit" class="space-y-1">
        <FieldLabel :for="`${fieldId}-${unit}`">{{ t(`lendingOffer.terms.priceIn.${unit}`) }}</FieldLabel>
        <DecimalInput :id="`${fieldId}-${unit}`" :model-value="eurosIn(unit)" :disabled="disabled"
                      :data-testid="`lending-terms-price-${unit}`" @update:model-value="value => setPrice(unit, value)"/>
      </div>
    </div>
    <div v-if="!onlyPrice" class="grid grid-cols-1 gap-3 sm:grid-cols-3">
      <div class="space-y-1">
        <FieldLabel :for="noteId">{{ t('lendingOffer.terms.note') }}</FieldLabel>
        <TextInput :id="noteId" :model-value="draft.note" :placeholder="t('lendingOffer.terms.notePlaceholder')" :disabled="disabled"
                   data-testid="lending-terms-note" @update:model-value="value => set('note', value ?? '')"/>
      </div>
      <div class="space-y-1">
        <FieldLabel :for="maxId">{{ t('lendingOffer.terms.maxPerRequest') }}</FieldLabel>
        <NumberInput :id="maxId" :model-value="maxPerRequest" :disabled="disabled" data-testid="lending-terms-max"
                     @update:model-value="value => set('maxPerRequest', value)"/>
      </div>
      <div class="space-y-1">
        <FieldLabel :for="longestId">{{ t('lendingOffer.terms.longestDays') }}</FieldLabel>
        <NumberInput :id="longestId" :model-value="longestDays" :placeholder="t('lendingOffer.terms.longestDaysPlaceholder')"
                     :disabled="disabled" data-testid="lending-terms-longest" @update:model-value="value => set('longestDays', value)"/>
      </div>
    </div>
  </div>
</template>
